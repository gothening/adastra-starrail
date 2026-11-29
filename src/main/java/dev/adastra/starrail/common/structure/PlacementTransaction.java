package dev.adastra.starrail.common.structure;

import java.util.ArrayList;
import java.util.List;

/** Two phases: inspect the WHOLE reserved volume, then journal, then mutate. */
public final class PlacementTransaction<P, S> {
    public record Change<P, S>(P position, S before, S after) {}
    public interface World<P, S> {
        void check(P position);
        S read(P position);
        void write(P position, S state);
        void journal(List<Change<P, S>> changes);
        void commit();
        void abort();
        default void beforeRollback() {}
    }
    public void execute(World<P, S> world, List<P> reserved, List<Change<P, S>> changes) {
        for (P position : reserved) world.check(position);
        for (Change<P, S> change : changes) {
            if (!world.read(change.position()).equals(change.before())) throw new IllegalStateException("空间在预检后发生变化");
        }
        world.journal(List.copyOf(changes));
        List<Change<P, S>> applied = new ArrayList<>();
        try {
            for (Change<P, S> change : changes) {
                // Include the failing write: adapters may throw after mutating the world.
                applied.add(change);
                world.write(change.position(), change.after());
            }
            world.commit();
        } catch (RuntimeException failure) {
            boolean rolledBack = true;
            try { world.beforeRollback(); }
            catch (RuntimeException cleanupFailure) {failure.addSuppressed(cleanupFailure);rolledBack=false;}
            for (int i = applied.size() - 1; i >= 0; --i) {
                Change<P, S> change = applied.get(i);
                try { world.write(change.position(), change.before()); }
                catch (RuntimeException rollbackFailure) { failure.addSuppressed(rollbackFailure); rolledBack = false; }
            }
            // Keep the durable journal if any rollback write failed.
            if (rolledBack) world.abort();
            throw failure;
        }
    }
}
