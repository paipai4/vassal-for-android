package VASSAL.awt.font;

import java.awt.geom.AffineTransform;

public class FontRenderContext implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final AffineTransform tx;
    private final boolean isAntiAliased;
    private final boolean usesFractionalMetrics;

    public FontRenderContext(AffineTransform tx, boolean isAntiAliased, boolean usesFractionalMetrics) {
        this.tx = tx == null ? new AffineTransform() : tx;
        this.isAntiAliased = isAntiAliased;
        this.usesFractionalMetrics = usesFractionalMetrics;
    }

    protected FontRenderContext() {
        this.tx = new AffineTransform();
        this.isAntiAliased = true;
        this.usesFractionalMetrics = false;
    }

    public AffineTransform getTransform() { return tx; }
    public boolean isAntiAliased() { return isAntiAliased; }
    public boolean usesFractionalMetrics() { return usesFractionalMetrics; }
    public boolean equals(Object obj) { return obj instanceof FontRenderContext; }
    public int hashCode() { return 0; }
}
