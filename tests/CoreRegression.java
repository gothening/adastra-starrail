import dev.adastra.starrail.common.structure.GridRotation;
import dev.adastra.starrail.common.structure.PlacementTransaction;
import java.util.*;

/** Runs without Minecraft initialization; failures throw, so exit 0 means all assertions ran. */
public final class CoreRegression {
    private static int tests;
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static final class FakeWorld implements PlacementTransaction.World<Integer,String> {
        final Map<Integer,String> blocks=new HashMap<>();final List<String> calls=new ArrayList<>();
        int conflict=-1,failWrite=-1;boolean journalFailure,commitFailure,rollbackFailure,journal,committed,aborted;
        boolean failed;
        public void check(Integer p){calls.add("check:"+p);if(p==conflict)throw new IllegalStateException("occupied");}
        public String read(Integer p){return blocks.getOrDefault(p,"air");}
        public void write(Integer p,String state){calls.add("write:"+p+":"+state);blocks.put(p,state);if(state.equals("stone") && p==failWrite && !failed){failed=true;throw new IllegalStateException("failure after mutation");}if(state.equals("air")&&rollbackFailure)throw new IllegalStateException("rollback unavailable");}
        public void journal(List<PlacementTransaction.Change<Integer,String>> changes){calls.add("journal");if(journalFailure)throw new IllegalStateException("disk full");journal=true;}
        public void commit(){calls.add("commit");if(commitFailure)throw new IllegalStateException("commit disk full");committed=true;journal=false;}
        public void abort(){calls.add("abort");aborted=true;journal=false;}
    }
    private static List<PlacementTransaction.Change<Integer,String>> changes(){return List.of(new PlacementTransaction.Change<>(1,"air","stone"),new PlacementTransaction.Change<>(2,"air","stone"));}
    private static void execute(FakeWorld w){new PlacementTransaction<Integer,String>().execute(w,List.of(0,1,2,3),changes());}
    private static void fails(Runnable action){boolean caught=false;try{action.run();}catch(IllegalStateException expected){caught=true;}check(caught,"expected failure");}
    private static void test(String name,Runnable action){action.run();tests++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        test("reserve-air conflict prevents every write",()->{var w=new FakeWorld();w.conflict=3;fails(()->execute(w));check(w.blocks.isEmpty()&&!w.journal,"preflight wrote world/journal");});
        test("permission veto on first cell prevents writes",()->{var w=new FakeWorld();w.conflict=0;fails(()->execute(w));check(w.calls.size()==1&&w.blocks.isEmpty(),"veto ignored");});
        test("journal failure prevents mutation",()->{var w=new FakeWorld();w.journalFailure=true;fails(()->execute(w));check(w.blocks.isEmpty(),"write before durable journal");});
        test("changed state before journal rejected",()->{var w=new FakeWorld();w.blocks.put(2,"chest");fails(()->execute(w));check(!w.journal&&w.read(2).equals("chest"),"stale state overwritten");});
        test("successful commit follows full-volume preflight",()->{var w=new FakeWorld();execute(w);check(w.committed&&!w.journal&&w.read(1).equals("stone"),"commit missing");check(w.calls.subList(0,5).equals(List.of("check:0","check:1","check:2","check:3","journal")),"phase ordering incorrect");});
        test("exception after first write rolls back failing cell",()->{var w=new FakeWorld();w.failWrite=1;fails(()->execute(w));check(w.read(1).equals("air")&&w.read(2).equals("air")&&w.aborted,"partial first write remained");});
        test("exception after second write rolls back reverse order",()->{var w=new FakeWorld();w.failWrite=2;fails(()->execute(w));check(w.read(1).equals("air")&&w.read(2).equals("air")&&w.aborted,"partial structure remained");int n=w.calls.size();check(w.calls.subList(n-3,n).equals(List.of("write:2:air","write:1:air","abort")),"rollback order incorrect");});
        test("commit failure rolls back world",()->{var w=new FakeWorld();w.commitFailure=true;fails(()->execute(w));check(w.read(1).equals("air")&&w.read(2).equals("air")&&w.aborted,"failed commit was accepted");});
        test("rollback failure retains durable recovery journal",()->{var w=new FakeWorld();w.failWrite=2;w.rollbackFailure=true;fails(()->execute(w));check(w.journal&&!w.aborted,"lost recovery journal");});
        test("rotation four turns is identity for full non-square volume",()->{for(int x=0;x<17;x++)for(int z=0;z<57;z++){var p=new GridRotation.Point(x,3,z);for(int i=0;i<4;i++)p=GridRotation.rotate(p.x(),p.y(),p.z(),1);check(p.equals(new GridRotation.Point(x,3,z)),"rotation drift");}});
        test("rotated reserved extents include negative corners",()->{Set<GridRotation.Point> points=new HashSet<>();for(int x=0;x<17;x++)for(int z=0;z<57;z++)points.add(GridRotation.rotate(x,0,z,1));check(points.size()==969&&points.contains(new GridRotation.Point(-56,0,16))&&points.contains(new GridRotation.Point(0,0,0)),"rotated bounds incomplete");});
        System.out.println("CORE REGRESSION: "+tests+" passed");
    }
}
