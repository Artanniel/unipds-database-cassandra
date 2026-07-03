import org.springframework.data.cassandra.core.cql.session.init.ResourceKeyspacePopulator;
public class TestPop {
    public static void main(String[] args) {
        ResourceKeyspacePopulator p = new ResourceKeyspacePopulator();
        java.util.Arrays.stream(p.getClass().getMethods()).forEach(System.out::println);
    }
}
