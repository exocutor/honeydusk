package honeydusk.burden;

import java.util.AbstractList;
import java.util.List;
import java.util.RandomAccess;

// a list of nodes that books the time to the owner of the node taken from it last
public final class Watched<Node> extends AbstractList<Node> implements RandomAccess {
    private final List<Node> nodes;

    public Watched(List<Node> nodes) { this.nodes = nodes; }

    @Override
    public Node get(int index) {
        Node node = nodes.get(index);
        Ledger.follow(node);
        return node;
    }

    @Override public int size() { return nodes.size(); }
}
