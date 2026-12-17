package java.awt;

import java.awt.event.ComponentListener;
import java.awt.event.FocusListener;
import java.awt.event.HierarchyListener;
import java.awt.event.InputMethodListener;
import java.awt.event.KeyListener;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelListener;
import java.awt.image.BufferedImage;
import java.awt.image.ImageObserver;
import java.awt.image.ImageProducer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

public class Component implements ImageObserver, MenuContainer, java.io.Serializable {
    private static final long serialVersionUID = 4613797578919906343L;

    protected String name;
    protected Container parent;
    protected int x;
    protected int y;
    protected int width;
    protected int height;
    protected boolean visible = true;
    protected boolean enabled = true;
    protected boolean focusable = true;
    protected Color foreground;
    protected Color background;
    protected Font font = new Font(Font.DIALOG, Font.PLAIN, 12);
    protected Cursor cursor;
    protected LayoutManager layoutMgr;
    private Map<String, Object> clientProperties;
    private final List<MouseListener> mouseListeners = new ArrayList<>();
    private final List<MouseMotionListener> mouseMotionListeners = new ArrayList<>();
    private final List<MouseWheelListener> mouseWheelListeners = new ArrayList<>();
    private final List<KeyListener> keyListeners = new ArrayList<>();
    private final List<FocusListener> focusListeners = new ArrayList<>();
    private final List<ComponentListener> componentListeners = new ArrayList<>();
    private final List<HierarchyListener> hierarchyListeners = new ArrayList<>();

    public Component() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Container getParent() {
        return parent;
    }

    public void setParent(Container parent) {
        this.parent = parent;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Dimension getSize() {
        return new Dimension(width, height);
    }

    public Dimension getSize(Dimension rv) {
        if (rv == null) {
            return new Dimension(width, height);
        }
        rv.setSize(width, height);
        return rv;
    }

    public void setSize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public void setSize(Dimension d) {
        setSize(d.width, d.height);
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public Point getLocation() {
        return new Point(x, y);
    }

    public Point getLocation(Point rv) {
        if (rv == null) {
            return new Point(x, y);
        }
        rv.setLocation(x, y);
        return rv;
    }

    public Point getLocationOnScreen() {
        int sx = x;
        int sy = y;
        Container p = parent;
        while (p != null) {
            sx += p.x;
            sy += p.y;
            p = p.parent;
        }
        return new Point(sx, sy);
    }

    public void setLocation(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void setLocation(Point p) {
        setLocation(p.x, p.y);
    }

    public Rectangle getBounds() {
        return new Rectangle(x, y, width, height);
    }

    public Rectangle getBounds(Rectangle rv) {
        if (rv == null) {
            return new Rectangle(x, y, width, height);
        }
        rv.setBounds(x, y, width, height);
        return rv;
    }

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void setBounds(Rectangle r) {
        setBounds(r.x, r.y, r.width, r.height);
    }

    public Dimension getPreferredSize() {
        return new Dimension(width, height);
    }

    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    public boolean isShowing() {
        return visible;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean b) {
        this.visible = b;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean b) {
        this.enabled = b;
    }

    public boolean isFocusable() {
        return focusable;
    }

    public void setFocusable(boolean focusable) {
        this.focusable = focusable;
    }

    public boolean isFocusOwner() {
        return false;
    }

    public void requestFocus() {
    }

    public boolean requestFocusInWindow() {
        return true;
    }

    public Color getForeground() {
        return foreground != null ? foreground : (parent != null ? parent.getForeground() : Color.black);
    }

    public void setForeground(Color c) {
        foreground = c;
    }

    public Color getBackground() {
        return background != null ? background : (parent != null ? parent.getBackground() : Color.white);
    }

    public void setBackground(Color c) {
        background = c;
    }

    public Font getFont() {
        return font;
    }

    public void setFont(Font f) {
        this.font = f;
    }

    public FontMetrics getFontMetrics(Font f) {
        return f == null ? null : f.getFontMetrics();
    }

    public Cursor getCursor() {
        return cursor;
    }

    public void setCursor(Cursor cursor) {
        this.cursor = cursor;
    }

    public Graphics getGraphics() {
        return null;
    }

    public GraphicsConfiguration getGraphicsConfiguration() {
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    public Toolkit getToolkit() {
        return Toolkit.getDefaultToolkit();
    }

    public void paint(Graphics g) {
    }

    public void paintAll(Graphics g) {
        paint(g);
    }

    public void update(Graphics g) {
        paint(g);
    }

    public void repaint() {
    }

    public void repaint(long tm) {
    }

    public void repaint(int x, int y, int width, int height) {
    }

    public void repaint(long tm, int x, int y, int width, int height) {
    }

    public void invalidate() {
    }

    public void validate() {
    }

    public void revalidate() {
    }

    public void doLayout() {
    }

    public void layout() {
        doLayout();
    }

    public LayoutManager getLayout() {
        return layoutMgr;
    }

    public void setLayout(LayoutManager mgr) {
        this.layoutMgr = mgr;
    }

    public void addNotify() {
    }

    public void removeNotify() {
    }

    public Insets getInsets() {
        return new Insets(0, 0, 0, 0);
    }

    public boolean imageUpdate(Image img, int infoflags, int x, int y, int width, int height) {
        return false;
    }

    public Image createImage(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    public Image createImage(ImageProducer producer) {
        return null;
    }

    public void addMouseListener(MouseListener l) {
        if (l != null) mouseListeners.add(l);
    }

    public void removeMouseListener(MouseListener l) {
        mouseListeners.remove(l);
    }

    public void addMouseMotionListener(MouseMotionListener l) {
        if (l != null) mouseMotionListeners.add(l);
    }

    public void removeMouseMotionListener(MouseMotionListener l) {
        mouseMotionListeners.remove(l);
    }

    public void addMouseWheelListener(MouseWheelListener l) {
        if (l != null) mouseWheelListeners.add(l);
    }

    public void removeMouseWheelListener(MouseWheelListener l) {
        mouseWheelListeners.remove(l);
    }

    public void addKeyListener(KeyListener l) {
        if (l != null) keyListeners.add(l);
    }

    public void removeKeyListener(KeyListener l) {
        keyListeners.remove(l);
    }

    public void addFocusListener(FocusListener l) {
        if (l != null) focusListeners.add(l);
    }

    public void removeFocusListener(FocusListener l) {
        focusListeners.remove(l);
    }

    public void addComponentListener(ComponentListener l) {
        if (l != null) componentListeners.add(l);
    }

    public void removeComponentListener(ComponentListener l) {
        componentListeners.remove(l);
    }

    public void addHierarchyListener(HierarchyListener l) {
        if (l != null) hierarchyListeners.add(l);
    }

    public void removeHierarchyListener(HierarchyListener l) {
        hierarchyListeners.remove(l);
    }

    public void addInputMethodListener(InputMethodListener l) {
    }

    public void enableInputMethods(boolean enable) {
    }

    public MouseListener[] getMouseListeners() {
        return mouseListeners.toArray(new MouseListener[0]);
    }

    public KeyListener[] getKeyListeners() {
        return keyListeners.toArray(new KeyListener[0]);
    }

    public Object getClientProperty(Object key) {
        return clientProperties == null ? null : clientProperties.get(String.valueOf(key));
    }

    public void putClientProperty(Object key, Object value) {
        if (clientProperties == null) {
            clientProperties = new HashMap<>();
        }
        if (value == null) {
            clientProperties.remove(String.valueOf(key));
        } else {
            clientProperties.put(String.valueOf(key), value);
        }
    }

    public boolean contains(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    public boolean contains(Point p) {
        return contains(p.x, p.y);
    }

    public Component getComponentAt(int x, int y) {
        return contains(x, y) ? this : null;
    }

    public void transferFocus() {
    }

    public void dispatchEvent(java.awt.AWTEvent e) {
    }

    public void remove(MenuComponent popup) {
    }

    public String toString() {
        return getClass().getName() + "[x=" + x + ",y=" + y + ",width=" + width + ",height=" + height + "]";
    }
}
