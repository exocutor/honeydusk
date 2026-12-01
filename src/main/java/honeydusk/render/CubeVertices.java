package honeydusk.render;

public interface CubeVertices {
    // the bytes one entity vertex takes: place, colour, texture place, overlay, light, normal
    int VERTEX_BYTES = 36;

    long honeydusk$reserve(int vertices);

    // the bytes one block vertex takes: place, colour, texture place, light
    int BLOCK_VERTEX_BYTES = 28;

    long honeydusk$reserveBlock(int vertices);
}
