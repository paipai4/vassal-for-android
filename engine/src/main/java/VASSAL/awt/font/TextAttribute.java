package VASSAL.awt.font;

import java.text.AttributedCharacterIterator;

public final class TextAttribute extends AttributedCharacterIterator.Attribute {
    private static final long serialVersionUID = 1L;
    public static final TextAttribute FAMILY = new TextAttribute("family");
    public static final TextAttribute WEIGHT = new TextAttribute("weight");
    public static final TextAttribute BOLD = new TextAttribute("weight");
    public static final TextAttribute SIZE = new TextAttribute("size");
    public static final TextAttribute POSTURE = new TextAttribute("posture");
    public static final TextAttribute ITALIC = new TextAttribute("posture");
    public static final TextAttribute UNDERLINE = new TextAttribute("underline");
    public static final TextAttribute STRIKETHROUGH = new TextAttribute("strikethrough");
    public static final TextAttribute FOREGROUND = new TextAttribute("foreground");
    public static final TextAttribute BACKGROUND = new TextAttribute("background");
    public static final TextAttribute SUPERSCRIPT = new TextAttribute("superscript");
    public static final TextAttribute TRANSFORM = new TextAttribute("transform");
    public static final TextAttribute JUSTIFICATION = new TextAttribute("justification");

    protected TextAttribute(String name) {
        super(name);
    }
}
