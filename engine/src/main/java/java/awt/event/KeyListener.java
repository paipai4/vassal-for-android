package java.awt.event;

import java.util.EventListener;

public interface KeyListener extends EventListener {
    void keyPressed(KeyEvent e);
    void keyReleased(KeyEvent e);
    void keyTyped(KeyEvent e);
}
