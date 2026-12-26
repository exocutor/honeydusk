package honeydusk.render;

public interface TaskInbox {
    // lays a section to be built beside the workers' queue, whoever holds it
    void honeydusk$hand(Object task);
}
