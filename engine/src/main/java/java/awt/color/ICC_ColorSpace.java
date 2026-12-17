package java.awt.color;

public class ICC_ColorSpace extends ColorSpace {
    private final ICC_Profile profile;

    public ICC_ColorSpace(ICC_Profile profile) {
        super(profile == null ? TYPE_RGB : profile.getColorSpaceType(), 3);
        this.profile = profile;
    }

    public ICC_Profile getProfile() {
        return profile;
    }
}
