package VASSAL.android.player;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.List;

/**
 * A game piece instance placed on a board, with the trait chain needed for
 * drawing and touch interaction.
 */
public class GPiece {
    public static final int ACT_LAYER_ACTIVATE = 1;
    public static final int ACT_LAYER_UP = 2;
    public static final int ACT_LAYER_DOWN = 3;
    public static final int ACT_LAYER_RESET = 4;
    public static final int ACT_MOVE_TOGGLE = 5;
    public static final int ACT_DELETE = 6;
    public static final int ACT_CLONE = 7;
    public static final int ACT_KEY = 8;

    public static class Action {
        public final int type;
        public String label;
        public final Trait trait;
        public final String keyId;
        public boolean enabled = true;
        // MultiLocationCommand context for this action.
        public String locName = "";
        public String locZone = "";
        public String locBoard = "";
        public String locMap = "";
        public String locX = "0";
        public String locY = "0";
        /** Sub-actions for grouped menus (e.g. MultiLocationCommand region/zone lists). */
        public final List<Action> children = new ArrayList<>();

        public Action(int type, String label, Trait trait) {
            this(type, label, trait, "");
        }

        public Action(int type, String label, Trait trait, String keyId) {
            this.type = type;
            this.label = label;
            this.trait = trait;
            this.keyId = keyId == null ? "" : keyId;
        }
    }

    public final VmodModule module;
    public final String defText;
    /** Stable VASSAL GameState piece id, used for online command synchronization. */
    public String vassalId = "";
    public final List<Trait> traits;
    public float x;
    public float y;
    public boolean selected;
    /** CounterDetailViewer "unrotatePieces": draw without FreeRotator rotation. */
    public boolean skipRotation;
    /** Previews (CounterDetailViewer, exported images) must not draw map-space trails. */
    public boolean suppressTrail;
    public String entryName = "";
    /** OCS StackOverride visibility (lazy default from trait kind). */
    public int ocsSecurity = -1;
    public boolean ocsHasZOC;
    public boolean ocsHasPZ;

    public GPiece(VmodModule module, String defText, List<Trait> traits, float x, float y) {
        this.module = module;
        this.defText = defText;
        this.traits = traits;
        this.x = x;
        this.y = y;
    }

    public Trait ocsTrait() {
        return OcsRuntime.ocsTrait(this);
    }

    public boolean isOcsPiece() {
        return ocsTrait() != null;
    }

    public int defaultOcsSecurity() {
        Trait t = ocsTrait();
        if (t == null) return OcsRuntime.OCS_CHANGE;
        if ("Land".equals(t.ocsCategory) || "Unit".equals(t.ocsCategory)) return OcsRuntime.OCS_VISIBLE;
        return OcsRuntime.OCS_CHANGE;
    }

    public int getOcsSecurity() {
        if (ocsSecurity < 0) ocsSecurity = defaultOcsSecurity();
        return ocsSecurity;
    }

    public void setOcsSecurity(int s) {
        ocsSecurity = s;
    }

    public Trait basic() {
        for (int i = traits.size() - 1; i >= 0; i--) {
            if ("piece".equals(traits.get(i).kind)) {
                return traits.get(i);
            }
        }
        return null;
    }

    public String getName() {
        String base = null;
        for (Trait t : traits) {
            if ("obs".equals(t.kind) && (isObscured(t) || isOcsMaskedTrait(t))) {
                String mask = t.obsMaskName == null || t.obsMaskName.isEmpty() ? "?" : t.obsMaskName;
                if (isObscuredToMe(t)) {
                    return mask;
                }
                if (isObscured(t)) {
                    base = (base == null ? rawName() : base) + "(" + mask + ")";
                }
            } else if ("basicName".equals(t.kind) && t.basicNameText != null && !t.basicNameText.isEmpty()) {
                if (base == null) base = t.basicNameText;
            }
        }
        return base != null ? base : rawName();
    }

    private String rawName() {
        Trait b = basic();
        return b == null ? "" : b.commonName;
    }

    /** Display-only translated name (VASSAL BasicPiece localized name). Game logic keeps getName(). */
    public String getDisplayName() {
        return module == null ? getName() : module.i18n.piece(getName());
    }

    public Trait findTrait(String kind) {
        if (kind == null) return null;
        for (Trait t : traits) {
            if (kind.equals(t.kind)) return t;
        }
        return null;
    }

    public List<Trait> findTraits(String kind) {
        List<Trait> out = new ArrayList<>();
        for (Trait t : traits) {
            if (kind != null && kind.equals(t.kind)) out.add(t);
        }
        return out;
    }

    public boolean hasKind(String kind) {
        return findTrait(kind) != null;
    }

    private boolean accessHas(String access, String owner) {
        return module == null || module.accessHas(access, owner);
    }

    private boolean accessCanModify(String access, String owner) {
        return module == null || module.accessCanModify(access, owner);
    }

    /** A Hideable piece hidden from the local player is treated as non-existent. */
    public boolean invisibleToMe() {
        if (module != null && module.ocs.present && isOcsPiece() && !module.ocs.userCanSee(this)) {
            return true;
        }
        for (Trait t : traits) {
            if ("hide".equals(t.kind) && t.hiddenBy != null && !t.hiddenBy.isEmpty()
                && !accessHas(t.hideAccess, t.hiddenBy)) {
                return true;
            }
        }
        return false;
    }

    public boolean isHiddenToOthers() {
        for (Trait t : traits) {
            if ("hide".equals(t.kind) && t.hiddenBy != null && !t.hiddenBy.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public boolean isObscured(Trait t) {
        return t != null && "obs".equals(t.kind) && t.obsObscuredBy != null
            && !t.obsObscuredBy.isEmpty() && !"null".equals(t.obsObscuredBy);
    }

    private boolean isOcsMaskedTrait(Trait t) {
        return t != null && "obs".equals(t.kind) && module != null && module.ocs.present
            && isOcsPiece() && module.ocs.isMasked(this);
    }

    public boolean isObscuredToMe(Trait t) {
        if (t != null && "obs".equals(t.kind) && module != null && module.ocs.present && isOcsPiece()) {
            if (!module.ocs.hiddenMovementOff) return module.ocs.isMasked(this);
            return isObscured(t) && !accessHas(t.obsAccess, t.obsObscuredBy);
        }
        return isObscured(t) && !accessHas(t.obsAccess, t.obsObscuredBy);
    }

    public boolean isObscuredToOthers(Trait t) {
        return isObscured(t);
    }

    public boolean canModifyObscured(Trait t) {
        if (t == null) return false;
        if (accessCanModify(t.obsAccess, t.obsObscuredBy)) return true;
        if (t.obsObscuredBy == null || t.obsObscuredBy.isEmpty()) return true;
        if (module != null && module.canUnmaskObscured(t.obsObscuredBy)) return true;
        String opt = t.obsOptions == null ? "" : t.obsOptions;
        if (opt.isEmpty()) return false;
        List<String> f = Seq.split(opt, '|');
        String override = f.isEmpty() ? "" : f.get(0);
        if ("true".equals(override)) return true;
        if ("false".equals(override)) return false;
        for (int i = 2; i < f.size(); i++) {
            if (t.obsObscuredBy.equals(f.get(i))) return true;
        }
        return false;
    }

    public String getObscureOwnerId(Trait t) {
        if (t == null) return "";
        if (module != null) return module.getEffectiveAccessId(t.obsAccess);
        return "me";
    }

    public String getObscureAccessId(Trait t) {
        return getObscureOwnerId(t);
    }

    public boolean canModifyHidden(Trait t) {
        return t != null && accessCanModify(t.hideAccess, t.hiddenBy);
    }

    public String getHideOwnerId(Trait t) {
        if (t == null) return "";
        if (module != null) return module.getEffectiveAccessId(t.hideAccess);
        return "me";
    }

    public void clearPeeking() {
        for (Trait t : traits) {
            if ("obs".equals(t.kind)) t.obsPeeking = false;
        }
    }

    private Trait findObscuredTrait() {
        for (Trait t : traits) {
            if ("obs".equals(t.kind) && (isObscured(t) || isOcsMaskedTrait(t))) {
                return t;
            }
        }
        return null;
    }

    public String getImageName() {
        Trait b = basic();
        return b == null ? "" : b.imageName;
    }

    private int propDepth;

    public String getProperty(String key) {
        if (key == null) {
            return null;
        }
        if (propDepth > 8) {
            return "";
        }
        Trait calc = null;
        propDepth++;
        try {
            if ("Immobile".equals(key) || "cannotMove".equals(key) || "NoStack".equals(key)
                || "IgnoreGrid".equals(key)) {
                boolean hasImmob = false;
                for (Trait t : traits) {
                    if (!"immob".equals(t.kind)) continue;
                    hasImmob = true;
                    if ("Immobile".equals(key)) {
                        if (t.immobMoveIfSelected || t.immobNeverMove) return "true";
                    } else if ("cannotMove".equals(key)) {
                        if (t.immobNeverMove) return "true";
                    } else if ("NoStack".equals(key)) {
                        if (!t.immobCanStack) return "true";
                    } else if ("IgnoreGrid".equals(key)) {
                        if (t.immobIgnoreGrid) return "true";
                    }
                }
                if (hasImmob) {
                    if ("NoStack".equals(key)) {
                        // fall through for mats
                    } else {
                        return "false";
                    }
                } else if (!"NoStack".equals(key)) {
                    return null;
                }
            }
            for (Trait t : traits) {
                if ("mark".equals(t.kind)) {
                    for (int i = 0; i < t.markerKeys.length && i < t.markerValues.length; i++) {
                        if (key.equals(t.markerKeys[i])) {
                            return t.markerValues[i];
                        }
                    }
                } else if ("label".equals(t.kind) && key.equals(t.labelPropertyName)) {
                    return t.labelText;
                } else if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                    // Standard Embellishment exposed properties: <layerName>_Image/_Name/_Level/_Active.
                    String pn = t.layerName == null ? "" : t.layerName;
                    if (!pn.isEmpty() && key.startsWith(pn + "_")) {
                        int lv = t.value;
                        if (key.equals(pn + "_Name")) {
                            int idx = lv > 0 ? lv - 1 : -1;
                            if (idx >= 0 && idx < t.layerNames.length) {
                                String s = t.layerNames[idx];
                                if (s == null) return "";
                                if (s.startsWith("+")) s = s.substring(1);
                                else if (s.endsWith("+") && !s.isEmpty()) s = s.substring(0, s.length() - 1);
                                return s;
                            }
                            return "";
                        }
                        if (key.equals(pn + "_Image")) {
                            int idx = lv > 0 ? lv - 1 : -1;
                            return idx >= 0 && idx < t.layerImages.length ? t.layerImages[idx] : "";
                        }
                        if (key.equals(pn + "_Level")) return String.valueOf(lv);
                        if (key.equals(pn + "_Active")) return String.valueOf(lv > 0);
                    }
                } else if ("PROP".equals(t.kind) && key.equals(t.dynKey)) {
                    return t.dynValue;
                } else if ("macro".equals(t.kind) && t.macroIndex && key.equals(t.macroIndexProperty)) {
                    return String.valueOf(t.macroIndexValue);
                } else if ("basicName".equals(t.kind) && t.basicNameText != null && !t.basicNameText.isEmpty()
                    && ("BasicName".equals(key) || "basicName".equals(key)
                    || "pieceName".equals(key) || "name".equals(key))) {
                    return t.basicNameText;
                } else if ("obs".equals(t.kind)) {
                    if ("Obscured".equals(key) || "obscured".equals(key)) return isObscured(t) ? "true" : "false";
                    if ("ObscuredToMe".equals(key)) return isObscuredToMe(t) ? "true" : "false";
                    if ("ObscuredToOthers".equals(key)) return isObscuredToOthers(t) ? "true" : "false";
                    if ("ObscuredBy".equals(key) || "obs".equals(key)) return t.obsObscuredBy == null ? "" : t.obsObscuredBy;
                } else if ("hide".equals(t.kind)) {
                    if ("HiddenBy".equals(key)) return t.hiddenBy == null ? "" : t.hiddenBy;
                    if ("InvisibleToMe".equals(key)) {
                        boolean v = t.hiddenBy != null && !t.hiddenBy.isEmpty() && !accessHas(t.hideAccess, t.hiddenBy);
                        return v ? "true" : "false";
                    }
                    if ("InvisibleToOthers".equals(key)) {
                        return t.hiddenBy != null && !t.hiddenBy.isEmpty() ? "true" : "false";
                    }
                } else if ("mat".equals(t.kind)) {
                    if ("MatName".equals(key)) return t.matName;
                    if ("MatID".equals(key)) return (t.matName == null ? "" : t.matName) + "_" + vassalId;
                    if ("MatNumCargo".equals(key)) return String.valueOf(liveMatCargoCount(t));
                    if ("MatContents".equals(key)) return liveMatCargoIds(t);
                    if ("NoStack".equals(key)) return "true";
                } else if ("matPiece".equals(t.kind)) {
                    if ("IsCargo".equals(key)) return "true";
                    GPiece mat = module == null || t.mcMatId == null || t.mcMatId.isEmpty()
                        ? null : module.lookupPiece(t.mcMatId);
                    if ("CurrentMat".equals(key)) {
                        Trait mt = mat == null ? null : mat.findTrait("mat");
                        return mat == null ? "null" : (mt == null || mt.matName.isEmpty() ? mat.getName() : mt.matName);
                    }
                    if ("CurrentMatID".equals(key)) {
                        Trait mt = mat == null ? null : mat.findTrait("mat");
                        return mat == null ? "null" : (mt == null ? "" : mt.matName) + "_" + t.mcMatId;
                    }
                    if ("CurrentMatX".equals(key)) return mat == null ? "0" : String.valueOf(Math.round(mat.x));
                    if ("CurrentMatY".equals(key)) return mat == null ? "0" : String.valueOf(Math.round(mat.y));
                    if ("CurrentMatOffsetX".equals(key)) return mat == null ? "0" : String.valueOf(Math.round(mat.x - x));
                    if ("CurrentMatOffsetY".equals(key)) return mat == null ? "0" : String.valueOf(Math.round(mat.y - y));
                    if ("CurrentMatPieceName".equals(key)) return mat == null ? "null" : mat.getName();
                    if ("CurrentMatBasicName".equals(key)) return mat == null ? "null" : mat.rawName();
                } else if ("attach".equals(t.kind)) {
                    if ("AttachName".equals(key)) return t.attachName;
                    if ("AttachCount".equals(key) || ((t.attachName == null ? "" : t.attachName) + "_AttachCount").equals(key)) {
                        return String.valueOf(liveAttachCount(t));
                    }
                    if ("AttachList".equals(key)) return liveAttachList(t);
                    String prefix = (t.attachName == null ? "" : t.attachName) + "_";
                    if (key.startsWith(prefix) && key.length() > prefix.length()) {
                        // Property forwarding from the first attached piece (VASSAL Attachment behaviour).
                        GPiece target = firstAttached(t);
                        if (target != null) return target.getProperty(key.substring(prefix.length()));
                    }
                } else if (t.isOcs()) {
                    // OCS counters: StackOverride security drives Invisible/Restricted.
                    if ("Invisible".equals(key)) {
                        return module == null || module.ocs.userCanSee(this) ? "false" : "true";
                    }
                    if ("Restricted".equals(key) || "RestrictedMovement".equals(key)) {
                        return module == null || module.ocs.userCanChange(this) ? "false" : "true";
                    }
                    if ("OCSSide".equals(key)) return String.valueOf(t.ocsSide);
                    if ("OCSFactors".equals(key)) return t.ocsFactors == null ? "" : t.ocsFactors;
                    if ("OCSDivision".equals(key)) return t.ocsDivision == null ? "" : t.ocsDivision;
                    if ("OCSCode".equals(key)) return t.kind;
                    if ("OCSCategory".equals(key)) return t.ocsCategory;
                } else if (t.rsrTrait) {
                    int idx = rsrTraitIndex(key);
                    if (idx >= 0) return rsrStateVal(t, idx);
                } else if (t.rsrGlobal) {
                    int idx = rsrGlobalIndex(key);
                    if (idx >= 0) return rsrStateVal(t, idx);
                } else if (t.rsrImmob) {
                    if ("cannotMove".equals(key)) {
                        return module != null && module.rsrDebug != 0 ? "false" : "true";
                    }
                } else if ("propertysheet".equals(t.kind)) {
                    String pv = lookupPropertySheet(t, key);
                    if (pv != null) return pv;
                } else if ("restrict".equals(t.kind)) {
                    if ("Restricted".equals(key)) {
                        return isRestricted() ? "true" : "false";
                    }
                    if ("RestrictedMovement".equals(key)) {
                        return (isRestricted() && t.restrictMovement) ? "true" : "false";
                    }
                } else if ("button".equals(t.kind)) {
                    if ("LaunchPopupMenu".equals(key)) return t.abLaunchPopupMenu ? "true" : "false";
                } else if ("locCommand".equals(t.kind)) {
                    if ("LocationOfCommand".equals(key)) return t.mlEvalName;
                    if ("ZoneOfCommand".equals(key)) return t.mlEvalZone;
                    if ("BoardOfCommand".equals(key)) return t.mlEvalBoard;
                    if ("MapOfCommand".equals(key)) return t.mlEvalMap;
                    if ("XOfCommand".equals(key)) return t.mlEvalX;
                    if ("YOfCommand".equals(key)) return t.mlEvalY;
                } else if ("calcProp".equals(t.kind) && key.equals(t.calcName)) {
                    calc = t;
                    break;
                }
            }
            if (calc != null) {
                Object v = ExprEval.eval(calc.calcExpr, this, (k, piece) -> piece.getProperty(k));
                return ExprEval.asString(v);
            }
            return null;
        } catch (Throwable ex) {
            return "";
        } finally {
            propDepth--;
        }
    }

    private List<GPiece> liveMatCargo(Trait mat) {
        List<GPiece> out = new ArrayList<>();
        if (mat == null || module == null) return out;
        for (String id : mat.matContents) {
            GPiece q = module.lookupPiece(id);
            if (q != null && q != this) out.add(q);
        }
        return out;
    }

    private int liveMatCargoCount(Trait mat) {
        return liveMatCargo(mat).size();
    }

    private String liveMatCargoIds(Trait mat) {
        StringBuilder sb = new StringBuilder();
        for (GPiece q : liveMatCargo(mat)) {
            if (sb.length() > 0) sb.append(',');
            sb.append(q.vassalId);
        }
        return sb.toString();
    }

    private List<GPiece> liveAttached(Trait attach) {
        List<GPiece> out = new ArrayList<>();
        if (attach == null || module == null) return out;
        for (String id : attach.attachContents) {
            GPiece q = module.lookupPiece(id);
            if (q != null && q != this) out.add(q);
        }
        return out;
    }

    public List<GPiece> attachedPieces(String attachmentName) {
        List<GPiece> out = new ArrayList<>();
        for (Trait t : traits) {
            if ("attach".equals(t.kind)
                && (attachmentName == null ? t.attachName == null : attachmentName.equals(t.attachName))) {
                out.addAll(liveAttached(t));
            }
        }
        return out;
    }

    private int liveAttachCount(Trait attach) {
        return liveAttached(attach).size();
    }

    private String liveAttachList(Trait attach) {
        StringBuilder sb = new StringBuilder();
        for (GPiece q : liveAttached(attach)) {
            if (sb.length() > 0) sb.append(',');
            sb.append(q.getName());
        }
        return sb.toString();
    }

    private GPiece firstAttached(Trait attach) {
        List<GPiece> l = liveAttached(attach);
        return l.isEmpty() ? null : l.get(0);
    }

    public String lookupPropertySheet(Trait ps, String key) {
        if (ps == null || key == null) return null;
        List<String> defs = Seq.split(ps.psDefinition == null ? "" : ps.psDefinition, '~');
        List<String> vals = Seq.split(ps.psState == null ? "" : ps.psState, '~');
        for (int i = 0; i < defs.size(); i++) {
            String def = defs.get(i);
            if (def == null || def.length() < 2) continue;
            String nm = def.substring(1);
            if (!key.equals(nm)) continue;
            String v = i < vals.size() ? vals.get(i) : "";
            int slash = v.indexOf('/');
            if (slash > 0 && def.charAt(0) >= '3' && def.charAt(0) <= '6') {
                v = v.substring(0, slash);
            }
            return v == null ? "" : v;
        }
        return null;
    }

    private boolean checkProperty(String name) {
        Object val = getProperty(name);
        if (val == null) {
            return false;
        }
        if (val instanceof String) {
            String s = (String) val;
            return !s.isEmpty() && !"false".equals(s) && !"0".equals(s);
        }
        if (val instanceof Boolean) {
            return (Boolean) val;
        }
        return true;
    }

    public void updateFollowProperties() {
        for (Trait t : traits) {
            if (("emb2".equals(t.kind) || "emb1".equals(t.kind)) && t.followProperty && !t.propertyName.isEmpty()) {
                int n = t.nValues();
                if (n <= 0) {
                    continue;
                }
                String val = getProperty(t.propertyName);
                if (val == null || val.isEmpty()) {
                    val = String.valueOf(t.firstLevelValue);
                }
                try {
                    int pv = Integer.parseInt(val.trim());
                    int v = pv - t.firstLevelValue + 1;
                    if (v <= 0) {
                        v = 1;
                    }
                    if (v > n) {
                        v = n;
                    }
                    t.value = t.value > 0 ? v : -v;
                } catch (NumberFormatException ignored) {
                }
            }
        }
    }

    private boolean layerVisibleByProperty(Trait t) {
        if (!t.followProperty || t.onlyPropertyName.isEmpty()) {
            return true;
        }
        return checkProperty(t.onlyPropertyName) == "true".equals(t.onlyPropertyState);
    }

    /** Rotation of this piece's own FreeRotator traits. */
    public double getRotationAngle() {
        double total = 0.0;
        for (Trait t : traits) {
            if ("rotate".equals(t.kind)) {
                if (t.rotFacings <= 1) {
                    total += t.rotFreeAngle;
                } else {
                    total += -t.rotAngleIndex * (360.0 / t.rotFacings);
                }
            }
        }
        return total;
    }

    /** Rotation including MatCargo relative facing to its Mat's FreeRotator. */
    public double getEffectiveRotationAngle() {
        double total = getRotationAngle();
        Trait mc = findTrait("matPiece");
        if (mc != null && mc.mcMaintainFacing && mc.mcMatId != null && !mc.mcMatId.isEmpty()
            && module != null) {
            GPiece mat = module.lookupPiece(mc.mcMatId);
            if (mat != null && mat != this) {
                total += mat.getRotationAngle();
            }
        }
        return total;
    }

    public void draw(Canvas canvas, Paint paint) {
        int saveCount = canvas.save();
        try {
            drawImpl(canvas, paint);
        } catch (Throwable t) {
            // A broken custom/unknown trait must never abort the whole frame.
        } finally {
            canvas.restoreToCount(saveCount);
        }
    }

    private void drawImpl(Canvas canvas, Paint paint) {
        updateFollowProperties();
        if (invisibleToMe()) {
            return;
        }
        double rot = skipRotation ? 0.0 : getEffectiveRotationAngle();
        boolean rotated = Math.abs(rot) > 0.001;
        if (rotated) {
            canvas.save();
            canvas.rotate((float) (-rot), x, y);
        }
        Trait hide = null;
        for (Trait t : traits) {
            if ("hide".equals(t.kind) && t.hiddenBy != null && !t.hiddenBy.isEmpty()) {
                hide = t;
                break;
            }
        }
        int hideAlpha = 255;
        if (hide != null) {
            hideAlpha = (int) Math.round(Math.max(0.0, Math.min(1.0, hide.hideTransparency)) * 255.0);
            if (hideAlpha < 255) {
                canvas.saveLayerAlpha(null, Math.max(0, hideAlpha));
            }
            if ((hide.hideBgColor >>> 24) != 0) {
                RectF b = bounds();
                Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                bp.setColor(hide.hideBgColor);
                bp.setAlpha((int) (((hide.hideBgColor >>> 24) & 0xFF) * (hideAlpha / 255.0)));
                canvas.drawRoundRect(b, 5f, 5f, bp);
            }
        }
        Trait obscured = findObscuredTrait();
        if (obscured != null) {
            drawObscured(canvas, paint, obscured);
        } else {
            drawContent(canvas, paint);
        }
        if (hide != null && hideAlpha < 255) {
            canvas.restore();
        }
        if (rotated) {
            canvas.restore();
        }
    }

    private void drawContent(Canvas canvas, Paint paint) {
        for (int i = traits.size() - 1; i >= 0; i--) {
            Trait t = traits.get(i);
            if ("AreaOfEffect".equals(t.kind)) {
                drawArea(canvas, t);
            }
        }
        for (int i = traits.size() - 1; i >= 0; i--) {
            Trait t = traits.get(i);
            if ("piece".equals(t.kind)) {
                drawBasic(canvas, paint, t);
            } else if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                drawLayer(canvas, paint, t);
            } else if ("markmoved".equals(t.kind)) {
                drawMoved(canvas, paint, t);
            } else if ("footprint".equals(t.kind)) {
                drawTrail(canvas, paint, t);
            } else if ("label".equals(t.kind)) {
                drawLabel(canvas, paint, t);
            } else if ("info".equals(t.kind)) {
                drawInfo(canvas, t);
            }
        }
        drawBorders(canvas);
        drawRsrOverlay(canvas);
    }

    /**
     * RsrTrait.draw overlay: supply level, movement and (when displayed) combat
     * strengths. Keeps the counters readable on small Android screens while
     * preserving desktop state semantics.
     */
    private void drawRsrOverlay(Canvas canvas) {
        Trait rt = null;
        for (Trait t : traits) {
            if (t != null && t.rsrTrait) { rt = t; break; }
        }
        if (rt == null || rt.rsrState == null) return;
        int steps = rsrInt(rt, 0, 1);
        int curStep = rsrInt(rt, 1, 1);
        int supply = rsrInt(rt, 2, 0);
        int mv = rsrInt(rt, 5, 0);
        int retreating = rsrInt(rt, 15, 0);
        int advancing = rsrInt(rt, 16, 0);
        boolean displayStrength = "true".equalsIgnoreCase(rsrStr(rt, 20, "false"));
        int dispAtk = rsrInt(rt, 21, 0), dispDef = rsrInt(rt, 22, 0);
        StringBuilder label = new StringBuilder();
        if (supply > 0) label.append("S").append(supply).append(' ');
        if (displayStrength || (retreating > 0) || (advancing > 0)) {
            if (retreating > 0) label.append("R").append(retreating).append(' ');
            if (advancing > 0) label.append("A").append(advancing).append(' ');
            if (dispAtk > 0 || dispDef > 0) label.append(dispAtk).append('/').append(dispDef);
        }
        if (mv >= 1) {
            if (label.length() > 0) label.append(' ');
            label.append("M").append(mv);
        }
        if (steps > 1 && curStep != steps) {
            if (label.length() > 0) label.append(' ');
            label.append(curStep).append('/').append(steps);
        }
        if (label.length() == 0) return;
        RectF b = bounds();
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFFFFF);
        tp.setTextSize(Math.max(10f, Math.min(18f, Math.min(b.width(), b.height()) * 0.24f)));
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        float w = tp.measureText(label.toString()) + 4f;
        float h = tp.getTextSize() + 2f;
        float left = b.left + 1f;
        float top = b.top - h + 1f;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xB0000000);
        canvas.drawRect(left - 1f, top, left + w, top + h, bg);
        Paint.FontMetrics fm = tp.getFontMetrics();
        canvas.drawText(label.toString(), left + 1f, top + (h - fm.ascent - fm.descent) / 2f, tp);
    }

    private static int rsrInt(Trait t, int idx, int def) {
        if (t == null || t.rsrState == null || idx < 0 || idx >= t.rsrState.length) return def;
        String v = t.rsrState[idx];
        if (v == null || v.isEmpty()) return def;
        try { return (int) Math.round(Double.parseDouble(v.trim())); } catch (Exception e) { return def; }
    }

    private static String rsrStr(Trait t, int idx, String def) {
        if (t == null || t.rsrState == null || idx < 0 || idx >= t.rsrState.length) return def;
        String v = t.rsrState[idx];
        return v == null || v.isEmpty() ? def : v;
    }

    private void drawInfo(Canvas canvas, Trait t) {
        if (t == null || !t.infoShow || t.infoText == null || t.infoText.isEmpty()) return;
        String raw = t.infoText;
        // VASL TextInfo markup: ',' is a space, '^' starts a new line, 'r' switches to red.
        String[] lines = raw.split("\\^", -1);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create("Calibri", Typeface.NORMAL));
        tp.setTextSize(22f);
        float maxW = 0f;
        float lineH = tp.getFontMetrics().descent - tp.getFontMetrics().ascent + 2f;
        for (int i = 0; i < lines.length; i++) {
            lines[i] = lines[i].replace(',', ' ');
            maxW = Math.max(maxW, tp.measureText(lines[i]));
        }
        float pad = 6f;
        RectF b = bounds();
        float left = b.right + 6f;
        float top = y - (lines.length * lineH) / 2f;
        float w = Math.max(12f, maxW + pad * 2f);
        float h = Math.max(12f, lines.length * lineH + pad);
        Paint bg = new Paint();
        bg.setColor(0xFFFFFFFF);
        bg.setStyle(Paint.Style.FILL);
        canvas.drawRect(left, top, left + w, top + h, bg);
        Paint bd = new Paint(Paint.ANTI_ALIAS_FLAG);
        bd.setStyle(Paint.Style.STROKE);
        bd.setStrokeWidth(1f);
        bd.setColor(0xFF000000);
        canvas.drawRect(left, top, left + w, top + h, bd);
        float ty = top + pad / 2f - tp.getFontMetrics().ascent;
        for (int i = 0; i < lines.length; i++) {
            String s = lines[i];
            boolean red = false;
            if (s.startsWith("r")) { red = true; s = s.substring(1); }
            tp.setColor(red ? 0xFFCC0000 : 0xFF000000);
            canvas.drawText(s, left + pad, ty + i * lineH, tp);
        }
    }

    private boolean borderPropTrue(String name) {
        if (name == null || name.isEmpty()) return false;
        return checkProperty(name);
    }

    private boolean borderVisible(Trait t) {
        if (t.borderProp == null || t.borderProp.isEmpty()) return true;
        boolean p1 = borderPropTrue(t.borderProp);
        if (t.borderProp2 == null || t.borderProp2.isEmpty()) return p1;
        boolean p2 = borderPropTrue(t.borderProp2);
        String mode = t.borderCompare == null ? "AND" : t.borderCompare.toUpperCase(java.util.Locale.ROOT);
        if ("OR".equals(mode)) return p1 || p2;
        if ("XOR".equals(mode)) return p1 ^ p2;
        if ("NOR".equals(mode)) return !p1 && !p2;
        return p1 && p2;
    }

    private void drawBorders(Canvas canvas) {
        for (int i = traits.size() - 1; i >= 0; i--) {
            Trait t = traits.get(i);
            if (!"border".equals(t.kind) || t.borderThickness <= 0 || !borderVisible(t)) continue;
            RectF b = bounds();
            b.inset(-t.borderThickness / 2f, -t.borderThickness / 2f);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, t.borderThickness));
            p.setColor(t.borderColor);
            float rr = Math.min(8f, Math.min(b.width(), b.height()) / 4f);
            canvas.drawRoundRect(b, Math.max(0f, rr), Math.max(0f, rr), p);
        }
    }

    private Bitmap bitmap(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        return module.images.get(name);
    }

    private void drawBasic(Canvas canvas, Paint paint, Trait t) {
        Bitmap bmp = bitmap(t.imageName);
        if (bmp == null) {
            return;
        }
        float w = bmp.getWidth();
        float h = bmp.getHeight();
        float left = x - w / 2f;
        float top = y - h / 2f;
        canvas.drawBitmap(bmp, null, new RectF(left, top, left + w, top + h), paint);
    }

    private int[] layerRect(Trait t) {
        if (t.value <= 0) {
            return null;
        }
        int idx = t.value - 1;
        if (idx < 0 || idx >= t.layerImages.length) {
            return null;
        }
        String img = t.layerImages[idx];
        if (img == null || img.isEmpty()) {
            return null;
        }
        int[] sz = module.images.size(img);
        if (sz == null) {
            return null;
        }
        float s = (float) t.layerScale;
        int rw = (int) (s * sz[0]);
        int rh = (int) (s * sz[1]);
        int rx = (int) (s * (-sz[0] / 2)) + t.xOff;
        int ry = (int) (s * (-sz[1] / 2)) + t.yOff;
        return new int[]{rx, ry, rw, rh};
    }

    private void drawLayer(Canvas canvas, Paint paint, Trait t) {
        if (!layerVisibleByProperty(t) || t.value <= 0) {
            return;
        }
        int idx = t.value - 1;
        if (idx < 0 || idx >= t.layerImages.length) {
            return;
        }
        String img = t.layerImages[idx];
        Bitmap bmp = bitmap(img);
        if (bmp == null) {
            return;
        }
        int[] r = layerRect(t);
        if (r == null) {
            return;
        }
        float left = x + r[0];
        float top = y + r[1];
        canvas.drawBitmap(bmp, null, new RectF(left, top, left + r[2], top + r[3]), paint);
    }

    private void drawMoved(Canvas canvas, Paint paint, Trait t) {
        if (!t.hasMoved) {
            return;
        }
        // VASSAL MovementMarkable.draw skips the marker when GlobalOptions.showMarkMoved is off.
        if (module != null && !module.showMarkMoved) {
            return;
        }
        String icon = t.movedIcon;
        if (icon == null || icon.trim().isEmpty()) {
            return;
        }
        Bitmap bmp = bitmap(icon);
        if (bmp == null) {
            return;
        }
        // The module marker (BCS uses a tall vertical "MOVED" graphic) becomes
        // unreadable when zoomed far out. Fall back to a compact, zoom-independent
        // "M" badge on screen so moved state stays legible; at normal zoom the
        // module's own marker is unchanged.
        float mapScale = canvasScale(canvas);
        if (mapScale > 0.001f && bmp.getHeight() * mapScale < 15f) {
            drawMovedBadge(canvas);
            return;
        }
        float left = x + t.movedXOff;
        float top = y + t.movedYOff;
        canvas.drawBitmap(bmp, null, new RectF(left, top, left + bmp.getWidth(), top + bmp.getHeight()), paint);
    }

    private static float canvasScale(Canvas canvas) {
        try {
            android.graphics.Matrix m = new android.graphics.Matrix();
            canvas.getMatrix(m);
            float[] v = new float[9];
            m.getValues(v);
            float det = v[0] * v[4] - v[1] * v[3];
            return (float) Math.sqrt(Math.abs(det));
        } catch (Throwable ignored) {
            return 1f;
        }
    }

    private void drawMovedBadge(Canvas canvas) {
        try {
            android.graphics.Matrix m = new android.graphics.Matrix();
            canvas.getMatrix(m);
            float[] pt = new float[]{x, y};
            m.mapPoints(pt);
            canvas.save();
            canvas.setMatrix(null);
            float cx = pt[0] + 13f;
            float cy = pt[1] - 13f;
            float r = 10.5f;
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(0xFFD32F2F);
            canvas.drawRoundRect(cx - r, cy - r, cx + r, cy + r, 4f, 4f, bg);
            Paint bd = new Paint(Paint.ANTI_ALIAS_FLAG);
            bd.setStyle(Paint.Style.STROKE);
            bd.setStrokeWidth(1.5f);
            bd.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(cx - r, cy - r, cx + r, cy + r, 4f, 4f, bd);
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(0xFFFFFFFF);
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            tp.setTextSize(15f);
            tp.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = tp.getFontMetrics();
            canvas.drawText("M", cx, cy - (fm.ascent + fm.descent) / 2f, tp);
            canvas.restore();
        } catch (Throwable ignored) {
        }
    }

    private void drawMaskImage(Canvas canvas, Paint basePaint, String imageName) {
        if (imageName == null || imageName.isEmpty()) return;
        Bitmap back = bitmap(imageName);
        if (back == null) return;
        float w = back.getWidth();
        float h = back.getHeight();
        canvas.drawBitmap(back, null, new RectF(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f), basePaint);
    }

    private void drawMask(Canvas canvas, Paint basePaint, Trait t) {
        String img = t.obsImage;
        if (img != null && !img.isEmpty() && bitmap(img) != null) {
            drawMaskImage(canvas, basePaint, img);
            return;
        }
        float w;
        float h;
        Trait basic = basic();
        Bitmap bmp = basic == null ? null : bitmap(basic.imageName);
        if (bmp != null) {
            w = bmp.getWidth();
            h = bmp.getHeight();
        } else {
            RectF b = bounds();
            w = Math.max(20f, b.width());
            h = Math.max(20f, b.height());
        }
        RectF r = new RectF(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF5A5A5A);
        canvas.drawRoundRect(r, 5f, 5f, p);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFFFFF);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(Math.max(10f, Math.min(w, h) * 0.45f));
        String text = t.obsMaskName == null || t.obsMaskName.isEmpty() ? "?" : t.obsMaskName;
        Paint.FontMetrics fm = tp.getFontMetrics();
        canvas.drawText(text, x, y - (fm.ascent + fm.descent) / 2f, tp);
    }

    private void drawObscured(Canvas canvas, Paint basePaint, Trait t) {
        if (isObscuredToMe(t)) {
            drawMask(canvas, basePaint, t);
            return;
        }
        if (!isObscuredToOthers(t)) {
            drawContent(canvas, basePaint);
            return;
        }
        char style = t.obsDisplayStyle;
        switch (style) {
            case 'B':
                drawMask(canvas, basePaint, t);
                canvas.save();
                canvas.scale(0.5f, 0.5f, x, y);
                drawContent(canvas, basePaint);
                canvas.restore();
                break;
            case 'I':
                drawContent(canvas, basePaint);
                canvas.save();
                canvas.scale(0.5f, 0.5f, x, y);
                drawMask(canvas, basePaint, t);
                canvas.restore();
                break;
            case '2':
                drawMask(canvas, basePaint, t);
                canvas.save();
                canvas.scale(0.8f, 0.8f, x, y);
                drawContent(canvas, basePaint);
                canvas.restore();
                break;
            case 'P': {
                boolean peeking = selected && (t.obsDisplayArg == null || t.obsDisplayArg.isEmpty() || t.obsPeeking);
                if (peeking) drawContent(canvas, basePaint);
                else drawMask(canvas, basePaint, t);
                break;
            }
            case 'G':
                drawContent(canvas, basePaint);
                if (t.obsDisplayArg != null && !t.obsDisplayArg.isEmpty()) {
                    drawMaskImage(canvas, basePaint, t.obsDisplayArg);
                } else {
                    drawMaskImage(canvas, basePaint, t.obsImage);
                }
                break;
            default:
                drawContent(canvas, basePaint);
                break;
        }
    }

    private void drawArea(Canvas canvas, Trait t) {
        if (!(t.aoeAlwaysActive || t.aoeActive || t.aoeLocallyActive)) {
            return;
        }
        if (t.aoeMapShaderName != null && !t.aoeMapShaderName.isEmpty()) {
            return;
        }
        float radius = Math.max(1, t.aoeRadius);
        Trait basic = basic();
        VmodModule.MapDef md = (basic == null || module == null) ? null : module.findMap(basic.mapName);
        float hexScale = 0f;
        if (md != null) {
            float left = 0f;
            for (int bi = 0; bi < md.boards.size(); bi++) {
                VmodModule.BoardDef bd = md.boards.get(bi);
                float lx = x - left;
                GridArea g = null;
                if (bd.backgroundGrid != null && bd.backgroundGrid.gridType == GridArea.TYPE_HEX
                    && bd.backgroundGrid.containsPoint(lx, y)) {
                    g = bd.backgroundGrid;
                }
                for (GridArea z : bd.zones) {
                    if (z.gridType == GridArea.TYPE_HEX && z.containsPoint(lx, y)) {
                        g = z;
                        break;
                    }
                }
                if (g != null) {
                    hexScale = (float) Math.max(g.dx, g.dy);
                    break;
                }
                int[] sz = module.images.size(bd.image);
                left += sz != null ? sz[0] : 0f;
            }
        }
        if (hexScale > 0f) {
            radius = radius * hexScale * 0.85f;
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        int alpha = Math.max(0, Math.min(255, Math.round(t.aoeAlpha * 255f)));
        p.setColor((t.aoeColor & 0x00FFFFFF) | (alpha << 24));
        canvas.drawCircle(x, y, radius, p);
    }

    private boolean isTrailVisible(Trait t) {
        boolean hasKey = t.trailKeyId != null && !t.trailKeyId.isEmpty();
        if (t.trailGloballyVisible) {
            return t.trailGlobalVisibility || !hasKey;
        }
        return t.trailLocalVisibility || !hasKey;
    }

    private static int trailAlpha(int color, int pct) {
        int p = Math.max(0, Math.min(100, pct));
        int base = (color >>> 24) & 0xFF;
        return (int) ((base * p) / 100.0);
    }

    private void drawTrail(Canvas canvas, Paint basePaint, Trait t) {
        if (suppressTrail || !isTrailVisible(t) || t.trailPoints.isEmpty()) {
            return;
        }
        int pct = selected ? t.trailSelectedTransparency : t.trailUnselectedTransparency;
        // Desktop Footprint enforces a minimum 1px line on the map view;
        // convert that to world units so thin trails stay visible at fit zoom.
        float cs = canvasScale(canvas);
        float strokeW = Math.max((float) t.trailLineWidth,
            cs > 0.01f ? 1.5f / cs : 1.5f);
        Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        lineP.setStyle(Paint.Style.STROKE);
        lineP.setStrokeWidth(strokeW);
        lineP.setColor(t.trailLineColor);
        lineP.setAlpha(trailAlpha(t.trailLineColor, pct));
        Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillP.setStyle(Paint.Style.FILL);
        fillP.setColor(t.trailFillColor);
        fillP.setAlpha(trailAlpha(t.trailFillColor, pct));
        Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokeP.setStyle(Paint.Style.STROKE);
        strokeP.setStrokeWidth(strokeW);
        strokeP.setColor(t.trailLineColor);
        strokeP.setAlpha(trailAlpha(t.trailLineColor, pct));

        int[] prev = null;
        for (int[] pt : t.trailPoints) {
            if (prev != null) {
                canvas.drawLine(prev[0], prev[1], pt[0], pt[1], lineP);
            }
            prev = pt;
        }
        if (prev != null && (Math.abs(prev[0] - x) > 0.5f || Math.abs(prev[1] - y) > 0.5f)) {
            canvas.drawLine(prev[0], prev[1], x, y, lineP);
        }
        float r = Math.max(1f, t.trailCircleRadius);
        for (int[] pt : t.trailPoints) {
            if (Math.abs(pt[0] - x) <= 0.5f && Math.abs(pt[1] - y) <= 0.5f) {
                continue;
            }
            canvas.drawCircle(pt[0], pt[1], r, fillP);
            canvas.drawCircle(pt[0], pt[1], r, strokeP);
        }
    }

    public void initTrail(Trait t) {
        if (t.trailInitialized) {
            return;
        }
        t.trailLocalVisibility = t.trailInitiallyVisible;
        if (!t.trailEverInitialized) {
            t.trailGlobalVisibility = t.trailInitiallyVisible;
            t.trailEverInitialized = true;
        }
        t.trailInitialized = true;
    }

    public void recordTrailMove(String fromMap, float oldX, float oldY, String toMap) {
        for (Trait t : traits) {
            if (!"footprint".equals(t.kind)) {
                continue;
            }
            initTrail(t);
            if (fromMap != null && !fromMap.equals(toMap)) {
                resetTrailAtNewMap(t, toMap);
                continue;
            }
            if (t.trailStartMap == null || t.trailStartMap.isEmpty()) {
                t.trailStartMap = toMap == null ? "" : toMap;
            } else if (toMap != null && !t.trailStartMap.equals(toMap)) {
                resetTrailAtNewMap(t, toMap);
                continue;
            }
            int ox = Math.round(oldX);
            int oy = Math.round(oldY);
            int lastX = t.trailPoints.isEmpty() ? Integer.MIN_VALUE : t.trailPoints.get(t.trailPoints.size() - 1)[0];
            int lastY = t.trailPoints.isEmpty() ? Integer.MIN_VALUE : t.trailPoints.get(t.trailPoints.size() - 1)[1];
            if (lastX != ox || lastY != oy) {
                t.trailPoints.add(new int[]{ox, oy});
            }
        }
    }

    public void resetTrailAtNewMap(Trait t, String newMap) {
        initTrail(t);
        t.trailStartMap = newMap == null ? "" : newMap;
        t.trailPoints.clear();
        t.trailLastPointListSize = 0;
        t.trailPoints.add(new int[]{Math.round(x), Math.round(y)});
    }

    public void clearTrail(Trait t) {
        initTrail(t);
        t.trailPoints.clear();
        t.trailLastPointListSize = 0;
        t.trailPoints.add(new int[]{Math.round(x), Math.round(y)});
    }

    /**
     * VASSAL sets the MOVED property on the whole piece so every trait reacts:
     * markmoved flags flip and Footprint.setMoved initializes/records or clears
     * the movement trail. Used by Mark All Pieces Unmoved and Mark Moved keys.
     */
    public void setMovedState(boolean moved) {
        Trait basic = basic();
        String mapName = basic == null || basic.mapName == null || "null".equals(basic.mapName)
            ? "" : basic.mapName;
        for (Trait t : traits) {
            if ("markmoved".equals(t.kind)) {
                t.hasMoved = moved;
            } else if ("footprint".equals(t.kind)) {
                if (!moved) {
                    clearTrail(t);
                } else {
                    initTrail(t);
                    if (t.trailStartMap == null || t.trailStartMap.isEmpty()) {
                        t.trailStartMap = mapName;
                    }
                    int nx = Math.round(x);
                    int ny = Math.round(y);
                    int lastX = t.trailPoints.isEmpty() ? Integer.MIN_VALUE
                        : t.trailPoints.get(t.trailPoints.size() - 1)[0];
                    int lastY = t.trailPoints.isEmpty() ? Integer.MIN_VALUE
                        : t.trailPoints.get(t.trailPoints.size() - 1)[1];
                    if (lastX != nx || lastY != ny) {
                        t.trailPoints.add(new int[]{nx, ny});
                    }
                }
            }
        }
    }

    public boolean isRestricted() {
        for (Trait t : traits) {
            if (!"restrict".equals(t.kind)) continue;
            boolean restricted = false;
            if (t.restrictByPlayer) {
                String uid = module == null ? "me" : module.activePlayerId;
                restricted = t.restrictedOwner != null && !t.restrictedOwner.isEmpty()
                    && !t.restrictedOwner.equals(uid);
            }
            if (restricted || !t.restrictByPlayer) {
                String side = module == null ? "" : (module.activePlayerSide == null ? "" : module.activePlayerSide);
                restricted = true;
                if (t.restrictedSides != null) {
                    for (String s : t.restrictedSides) {
                        if (s != null && s.equals(side) && !side.isEmpty()) {
                            restricted = false;
                            break;
                        }
                    }
                }
            }
            if (restricted) return true;
        }
        return false;
    }

    public boolean isMovementRestricted() {
        for (Trait t : traits) {
            if (!"restrict".equals(t.kind) || !t.restrictMovement) continue;
            boolean restricted = false;
            if (t.restrictByPlayer) {
                String uid = module == null ? "me" : module.activePlayerId;
                restricted = t.restrictedOwner != null && !t.restrictedOwner.isEmpty()
                    && !t.restrictedOwner.equals(uid);
            }
            if (restricted || !t.restrictByPlayer) {
                String side = module == null ? "" : (module.activePlayerSide == null ? "" : module.activePlayerSide);
                restricted = true;
                if (t.restrictedSides != null) {
                    for (String s : t.restrictedSides) {
                        if (s != null && s.equals(side) && !side.isEmpty()) {
                            restricted = false;
                            break;
                        }
                    }
                }
            }
            if (restricted) return true;
        }
        return false;
    }

    private boolean restrictMatches(Trait t) {
        if (t == null || t.restrictExpr == null || t.restrictExpr.trim().isEmpty()) return true;
        try {
            Object v = ExprEval.eval(t.restrictExpr, this, new ExprEval.Resolver() {
                @Override public String get(String key, GPiece piece) {
                    String s = piece == null ? null : piece.getProperty(key);
                    return s == null ? "" : s;
                }
            });
            return ExprEval.isTrue(v);
        } catch (Throwable ex) {
            return false;
        }
    }

    public boolean isKeyRestricted(String keyId) {
        if (keyId == null || keyId.isEmpty()) return false;
        for (Trait t : traits) {
            if (!"hideCmd".equals(t.kind)) continue;
            if (!restrictMatches(t)) continue;
            if (t.restrictWatchKeys == null) continue;
            for (String wk : t.restrictWatchKeys) {
                if (keyId.equals(wk)) return true;
            }
        }
        return false;
    }

    private void applyRestrictCommands(List<Action> list) {
        for (Trait t : traits) {
            if (!"hideCmd".equals(t.kind) || !restrictMatches(t)) continue;
            if (t.restrictWatchKeys == null || t.restrictWatchKeys.length == 0) continue;
            boolean hide = !"Disable".equalsIgnoreCase(t.restrictAction);
            for (int i = list.size() - 1; i >= 0; i--) {
                Action a = list.get(i);
                if (a == null || a.keyId == null || a.keyId.isEmpty()) continue;
                boolean watched = false;
                for (String wk : t.restrictWatchKeys) {
                    if (a.keyId.equals(wk)) {
                        watched = true;
                        break;
                    }
                }
                if (!watched) continue;
                if (hide) list.remove(i);
                else a.enabled = false;
            }
        }
    }

    private static boolean pointInPolygon(int[] poly, float px, float py) {
        if (poly == null || poly.length < 6) return false;
        boolean inside = false;
        int n = poly.length / 2;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            int xi = poly[i * 2], yi = poly[i * 2 + 1];
            int xj = poly[j * 2], yj = poly[j * 2 + 1];
            boolean intersect = ((yi > py) != (yj > py))
                && (px < (float) (xj - xi) * (py - yi) / (float) (yj - yi) + xi);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    /** Hit test action-button hotspots of this piece at a world coordinate. */
    public Trait hitActionButton(float wx, float wy) {
        if (invisibleToMe() || isRestricted()) return null;
        for (Trait t : traits) {
            if ("obs".equals(t.kind) && isObscuredToMe(t)) break;
            if (!"button".equals(t.kind)) continue;
            if (t.abUseWholeShape) {
                if (contains(wx, wy)) return t;
                continue;
            }
            boolean hit = false;
            double rot = getEffectiveRotationAngle();
            float lx = wx - x;
            float ly = wy - y;
            if (Math.abs(rot) > 0.001) {
                double rad = Math.toRadians(rot);
                double cos = Math.cos(rad);
                double sin = Math.sin(rad);
                float rx = (float) (lx * cos - ly * sin);
                float ry = (float) (lx * sin + ly * cos);
                lx = rx;
                ly = ry;
            }
            if (t.abPolygon != null && t.abPolygon.length >= 6) {
                hit = pointInPolygon(t.abPolygon, lx, ly);
            } else if (t.abW > 0 && t.abH > 0) {
                hit = lx >= t.abX && lx <= t.abX + t.abW && ly >= t.abY && ly <= t.abY + t.abH;
            }
            if (!hit && Math.abs(rot) > 0.001) {
                // try the opposite rotation sign for legacy polygons authored in screen coordinates
                double rad = Math.toRadians(-rot);
                double cos = Math.cos(rad);
                double sin = Math.sin(rad);
                float rx = (float) ((wx - x) * cos - (wy - y) * sin);
                float ry = (float) ((wx - x) * sin + (wy - y) * cos);
                if (t.abPolygon != null && t.abPolygon.length >= 6) {
                    hit = pointInPolygon(t.abPolygon, rx, ry);
                } else if (t.abW > 0 && t.abH > 0) {
                    hit = rx >= t.abX && rx <= t.abX + t.abW && ry >= t.abY && ry <= t.abY + t.abH;
                }
            }
            if (hit) return t;
        }
        return null;
    }

    public boolean isSelectable() {
        for (Trait t : traits) {
            if ("immob".equals(t.kind) && t.immobNeverSelect) {
                return false;
            }
        }
        return true;
    }

    private static final String[] RSR_TRAIT_KEYS = {
        "Steps", "CurrentStep", "SupplyLevel", "Isolated", "StrengthID", "MovementLeft",
        "StartHex", "MoveIndex", "HlLoss", "HlAction", "HlMovement", "CombatAttacker",
        "CombatDefender", "CombatHex", "CombatLost", "CombatRetreating", "CombatAdvancing",
        "CombatAttacked", "Placed", "Moved", "DisplayStrength", "DisplayedAttack",
        "DisplayedDefence", "Reorganized", "CombatFired", "Repositioning",
        "CombatOverstackRetreating"
    };
    private static final String[] RSR_TRAIT_DEFAULTS = {
        "1", "1", "0", "0", "", "0", "", "0", "0", "0", "0", "0", "0", "", "0",
        "0", "0", "0", "0", "0", "false", "0", "0", "0", "0", "0", "0"
    };
    private static final String[] RSR_GLOBAL_KEYS = {
        "debug", "scenario_rules", "phase_parts", "phase_part", "last_moved_index",
        "combat_stage", "combat_mode", "attacker_hexes", "defender_hexes", "attacker_loss",
        "attacker_retreat", "defender_loss", "defender_retreat", "attacker_lost",
        "defender_lost", "urban_loss_required", "motorized_loss_required",
        "contested_loss_required", "evacuated", "repositioning_required", "phase_owner",
        "attacker_side", "defender_side", "game_status", "axis_normal_strat_hexes",
        "axis_emergency_strat_hexes", "finnish_strat_hexes", "romanian_strat_hexes",
        "soviet_strat_hexes", "new_rules_2010", "overstack_hexes"
    };

    private static int rsrTraitIndex(String key) {
        if (key == null) return -1;
        for (int i = 0; i < RSR_TRAIT_KEYS.length; i++) if (RSR_TRAIT_KEYS[i].equals(key)) return i;
        if ("DisplayedDefense".equals(key)) return 22;
        if ("CombatRetreating".equals(key)) return 15;
        return -1;
    }

    private static int rsrGlobalIndex(String key) {
        if (key == null) return -1;
        for (int i = 0; i < RSR_GLOBAL_KEYS.length; i++) if (RSR_GLOBAL_KEYS[i].equals(key)) return i;
        return -1;
    }

    private static String rsrStateVal(Trait t, int idx) {
        if (t == null) return "";
        if (t.rsrState == null || idx < 0 || idx >= t.rsrState.length) return "";
        String v = t.rsrState[idx];
        if (v == null || v.isEmpty()) {
            if (t.rsrTrait && idx < RSR_TRAIT_DEFAULTS.length) return RSR_TRAIT_DEFAULTS[idx];
            if (t.rsrGlobal) {
                if (idx == 1) return "6";
                if (idx == 0 || idx == 2 || idx == 3 || idx >= 4 && idx <= 6 || idx >= 9 && idx <= 19
                    || idx == 23 || idx == 29) return "0";
            }
            return "";
        }
        return v;
    }

    public boolean canDrag(boolean alreadySelected) {
        if (isMovementRestricted()) {
            return false;
        }
        if ("true".equals(getProperty("cannotMove"))) {
            return false;
        }
        if (module != null && module.ocs.present && isOcsPiece()
            && !module.ocs.userCanChange(this)) {
            return false;
        }
        for (Trait t : traits) {
            if ("immob".equals(t.kind)) {
                if (t.immobNeverMove) {
                    return false;
                }
                if (t.immobMoveIfSelected && !alreadySelected) {
                    return false;
                }
            }
        }
        return true;
    }

    public boolean ignoresGrid() {
        for (Trait t : traits) {
            if ("immob".equals(t.kind) && t.immobIgnoreGrid) {
                return true;
            }
            if ("matPiece".equals(t.kind) && t.mcMatId != null && !t.mcMatId.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public String formatLabelText(Trait t) {
        if (t.labelText == null || t.labelText.isEmpty()) {
            return "";
        }
        String fmt = t.labelText;
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < fmt.length()) {
            char c = fmt.charAt(i);
            if (c == '$') {
                int j = fmt.indexOf('$', i + 1);
                if (j > i + 1) {
                    String key = fmt.substring(i + 1, j);
                    String v;
                    if ("pieceName".equals(key) || "PieceName".equals(key) || "name".equals(key)) {
                        v = getName();
                    } else if (key.equals(t.labelPropertyName) || "label".equals(key) || "Label".equals(key)) {
                        v = t.labelText;
                    } else {
                        v = getProperty(key);
                    }
                    sb.append(v == null ? "" : v);
                    i = j + 1;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private static Typeface labelTypeface(String family, int style) {
        int st = Typeface.NORMAL;
        if ((style & 1) != 0) {
            st |= Typeface.BOLD;
        }
        if ((style & 2) != 0) {
            st |= Typeface.ITALIC;
        }
        String fam = family == null ? "" : family.toLowerCase(java.util.Locale.ROOT);
        if (fam.contains("mono") || fam.contains("courier")) {
            return Typeface.create(Typeface.MONOSPACE, st);
        }
        if (fam.contains("serif") || fam.contains("times")) {
            return Typeface.create(Typeface.SERIF, st);
        }
        if (fam.isEmpty() || fam.contains("dialog") || fam.contains("sans")) {
            return Typeface.create(Typeface.SANS_SERIF, st);
        }
        try {
            return Typeface.create(family, st);
        } catch (Throwable t) {
            return Typeface.create(Typeface.SANS_SERIF, st);
        }
    }

    private void drawLabel(Canvas canvas, Paint basePaint, Trait t) {
        String text = formatLabelText(t);
        if (text == null || text.isEmpty()) {
            return;
        }
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(labelTypeface(t.labelFontFamily, t.labelFontStyle));
        tp.setTextSize(Math.max(1, t.labelFontSize));
        tp.setColor(t.labelTextFg);
        float tw = tp.measureText(text);
        Paint.FontMetrics fm = tp.getFontMetrics();
        float th = fm.descent - fm.ascent;
        RectF b = bounds();
        float relLeft = b.left - x;
        float relRight = b.right - x;
        float relTop = b.top - y;
        float relBottom = b.bottom - y;
        float lx = t.labelHorizontalOffset;
        float ly = t.labelVerticalOffset;
        if (t.labelVerticalPos == 't') {
            ly += relTop;
        } else if (t.labelVerticalPos == 'b') {
            ly += relBottom;
        } else if (t.labelVerticalPos == 'c' || t.labelVerticalPos == 'm') {
            ly += (relTop + relBottom) / 2f;
        }
        if (t.labelHorizontalPos == 'l') {
            lx += relLeft;
        } else if (t.labelHorizontalPos == 'r') {
            lx += relRight;
        } else if (t.labelHorizontalPos == 'c' || t.labelHorizontalPos == 'm') {
            lx += (relLeft + relRight) / 2f;
        }
        if (t.labelVerticalJust == 'b') {
            ly -= th;
        } else if (t.labelVerticalJust == 'c') {
            ly -= th / 2f;
        }
        if (t.labelHorizontalJust == 'c') {
            lx -= tw / 2f;
        } else if (t.labelHorizontalJust == 'r') {
            lx -= tw;
        }
        canvas.save();
        if (t.labelRotateDegrees != 0) {
            canvas.rotate(t.labelRotateDegrees, x, y);
        }
        if ((t.labelTextBg >>> 24) != 0) {
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(t.labelTextBg);
            canvas.drawRect(x + lx, y + ly, x + lx + tw, y + ly + th, bg);
        }
        canvas.drawText(text, x + lx, y + ly - fm.ascent, tp);
        canvas.restore();
    }

    public RectF bounds() {
        updateFollowProperties();
        float l = Float.MAX_VALUE;
        float tp = Float.MAX_VALUE;
        float r = -Float.MAX_VALUE;
        float b = -Float.MAX_VALUE;
        boolean any = false;
        Trait basic = basic();
        if (basic != null) {
            Bitmap bmp = bitmap(basic.imageName);
            if (bmp != null) {
                l = x - bmp.getWidth() / 2f;
                r = x + bmp.getWidth() / 2f;
                tp = y - bmp.getHeight() / 2f;
                b = y + bmp.getHeight() / 2f;
                any = true;
            }
        }
        for (Trait t : traits) {
            if (("emb2".equals(t.kind) || "emb1".equals(t.kind)) && layerVisibleByProperty(t)) {
                int[] rr = layerRect(t);
                if (rr != null) {
                    l = Math.min(l, x + rr[0]);
                    tp = Math.min(tp, y + rr[1]);
                    r = Math.max(r, x + rr[0] + rr[2]);
                    b = Math.max(b, y + rr[1] + rr[3]);
                    any = true;
                }
            }
        }
        if (!any) {
            l = x - 25;
            r = x + 25;
            tp = y - 25;
            b = y + 25;
        }
        double rot = getEffectiveRotationAngle();
        if (Math.abs(rot) > 0.001) {
            double rad = Math.toRadians(rot);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            float ml = Float.MAX_VALUE;
            float mt = Float.MAX_VALUE;
            float mr = -Float.MAX_VALUE;
            float mb = -Float.MAX_VALUE;
            float[] xs = {l, r, r, l};
            float[] ys = {tp, tp, b, b};
            for (int i = 0; i < 4; i++) {
                float dx = xs[i] - x;
                float dy = ys[i] - y;
                float nx = (float) (x + dx * cos - dy * sin);
                float ny = (float) (y + dx * sin + dy * cos);
                ml = Math.min(ml, nx);
                mr = Math.max(mr, nx);
                mt = Math.min(mt, ny);
                mb = Math.max(mb, ny);
            }
            l = ml;
            r = mr;
            tp = mt;
            b = mb;
        }
        return new RectF(l, tp, r, b);
    }

    public boolean contains(float wx, float wy) {
        if (invisibleToMe()) {
            return false;
        }
        if (!bounds().contains(wx, wy)) {
            return false;
        }
        Trait nr = findTrait("nonRect2");
        if (nr == null) nr = findTrait("nonRect");
        if (nr == null) {
            return true;
        }
        Path path = buildNonRectPath(nr);
        if (path != null) {
            path.offset(x, y);
            Region region = new Region();
            Region clip = new Region((int) Math.floor(wx) - 2, (int) Math.floor(wy) - 2,
                (int) Math.ceil(wx) + 2, (int) Math.ceil(wy) + 2);
            if (region.setPath(path, clip)) {
                return region.contains(Math.round(wx), Math.round(wy));
            }
        }
        Trait b = basic();
        Bitmap bmp = b == null ? null : bitmap(b.imageName);
        if (bmp != null) {
            int px = Math.round(wx - x + bmp.getWidth() / 2f);
            int py = Math.round(wy - y + bmp.getHeight() / 2f);
            if (px < 0 || py < 0 || px >= bmp.getWidth() || py >= bmp.getHeight()) {
                return false;
            }
            return ((bmp.getPixel(px, py) >>> 24) & 0xFF) > 8;
        }
        return true;
    }

    private Path buildNonRectPath(Trait nr) {
        String spec = nr.nrShapeSpec == null ? "" : nr.nrShapeSpec.trim();
        if (spec.isEmpty()) return null;
        Path path = new Path();
        boolean any = false;
        try {
            if (spec.startsWith("d")) {
                String body = spec.substring(1).trim();
                String[] toks = body.split("\\s+");
                int i = 0;
                while (i < toks.length) {
                    String t = toks[i++];
                    if ("M".equals(t) && i + 1 < toks.length) {
                        float px = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float py = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        path.moveTo(px, py);
                        any = true;
                    } else if ("L".equals(t) && i + 1 < toks.length) {
                        float px = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float py = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        path.lineTo(px, py);
                        any = true;
                    } else if ("Q".equals(t) && i + 3 < toks.length) {
                        float x1 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float y1 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float x2 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float y2 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        path.quadTo(x1, y1, x2, y2);
                        any = true;
                    } else if ("C".equals(t) && i + 5 < toks.length) {
                        float x1 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float y1 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float x2 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float y2 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float x3 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        float y3 = (float) (Double.parseDouble(toks[i++]) * nr.nrScale);
                        path.cubicTo(x1, y1, x2, y2, x3, y3);
                        any = true;
                    } else if ("Z".equals(t)) {
                        path.close();
                    } else if ("N".equals(t)) {
                        break;
                    }
                }
            } else if (spec.indexOf(',') >= 0) {
                String[] toks = spec.split(",");
                int i = 0;
                while (i < toks.length) {
                    String t = toks[i++];
                    if (t.isEmpty()) continue;
                    char c = t.charAt(0);
                    if (c == 'c') {
                        path.close();
                    } else if ((c == 'm' || c == 'l') && i + 1 < toks.length) {
                        float px = (float) (Integer.parseInt(toks[i++].trim()) * nr.nrScale);
                        float py = (float) (Integer.parseInt(toks[i++].trim()) * nr.nrScale);
                        if (c == 'm') path.moveTo(px, py); else path.lineTo(px, py);
                        any = true;
                    } else if (c == 'n') {
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
            return any ? path : null;
        }
        return any ? path : null;
    }

    public List<Action> getActions() {
        List<Action> list = new ArrayList<>();
        for (Trait t : traits) {
            if ("emb2".equals(t.kind) || "emb1".equals(t.kind)) {
                if (t.nValues() > 0) {
                    boolean any = false;
                    if (!t.alwaysActive && !t.activateCommand.isEmpty()) {
                        if (t.activateKeyId.isEmpty()) {
                            t.activateKeyId = "X:emb2:" + System.identityHashCode(t) + ":a";
                        }
                        list.add(new Action(ACT_KEY, t.activateCommand, t, t.activateKeyId));
                        any = true;
                    }
                    if (!t.followProperty && t.nValues() > 1) {
                        if (!t.rndKeyId.isEmpty() && !t.embRndText.isEmpty()) {
                            list.add(new Action(ACT_KEY, t.embRndText, t, t.rndKeyId));
                        }
                        if (!t.upCommand.isEmpty()) {
                            if (t.upKeyId.isEmpty()) {
                                t.upKeyId = "X:emb2:" + System.identityHashCode(t) + ":u";
                            }
                            list.add(new Action(ACT_KEY, t.upCommand, t, t.upKeyId));
                            any = true;
                        }
                        if (!t.downCommand.isEmpty()) {
                            if (t.downKeyId.isEmpty()) {
                                t.downKeyId = "X:emb2:" + System.identityHashCode(t) + ":d";
                            }
                            list.add(new Action(ACT_KEY, t.downCommand, t, t.downKeyId));
                            any = true;
                        }
                    }
                    if (!t.followProperty && !t.resetCommand.isEmpty()) {
                        if (t.resetKeyId.isEmpty()) {
                            t.resetKeyId = "X:emb2:" + System.identityHashCode(t) + ":r";
                        }
                        list.add(new Action(ACT_KEY, t.resetCommand, t, t.resetKeyId));
                        any = true;
                    }
                    if (!any && t.nValues() > 1) {
                        String base = t.layerName.isEmpty() ? "层"
                            : (module == null ? t.layerName : module.i18n.piece(t.layerName));
                        if (t.upKeyId.isEmpty()) {
                            t.upKeyId = "X:emb2:" + System.identityHashCode(t) + ":u";
                        }
                        list.add(new Action(ACT_KEY, "切换" + base, t, t.upKeyId));
                        if (t.downKeyId.isEmpty()) {
                            t.downKeyId = "X:emb2:" + System.identityHashCode(t) + ":d";
                        }
                        list.add(new Action(ACT_KEY, "反向切换" + base, t, t.downKeyId));
                    }
                }
            } else if ("markmoved".equals(t.kind)) {
                String base = t.moveCommand.isEmpty() ? "移动标记" : t.moveCommand;
                if (t.keyId.isEmpty()) {
                    t.keyId = "X:markmoved:" + System.identityHashCode(t);
                }
                list.add(new Action(ACT_KEY, base, t, t.keyId));
            } else if ("delete".equals(t.kind)) {
                if (t.keyId.isEmpty()) {
                    t.keyId = "X:delete:" + System.identityHashCode(t);
                }
                list.add(new Action(ACT_KEY, t.commandName.isEmpty() ? "删除" : t.commandName, t, t.keyId));
            } else if ("clone".equals(t.kind)) {
                if (t.keyId.isEmpty()) {
                    t.keyId = "X:clone:" + System.identityHashCode(t);
                }
                list.add(new Action(ACT_KEY, t.commandName.isEmpty() ? "复制" : t.commandName, t, t.keyId));
            } else if ("sendto".equals(t.kind)) {
                if (!t.sendCommandName.isEmpty()) {
                    if (t.sendKeyId.isEmpty()) {
                        t.sendKeyId = "X:sendto:" + System.identityHashCode(t) + ":f";
                    }
                    list.add(new Action(ACT_KEY, t.sendCommandName, t, t.sendKeyId));
                }
                if (!t.sendBackCommand.isEmpty()) {
                    if (t.sendBackKeyId.isEmpty()) {
                        t.sendBackKeyId = "X:sendto:" + System.identityHashCode(t) + ":b";
                    }
                    list.add(new Action(ACT_KEY, t.sendBackCommand, t, t.sendBackKeyId));
                }
            } else if ("macro".equals(t.kind)) {
                if (!t.macroCommand.isEmpty() && !t.macroKeyId.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.macroCommand, t, t.macroKeyId));
                }
            } else if ("setprop".equals(t.kind)) {
                for (int i = 0; i < t.setpropCommandNames.length; i++) {
                    String nm = t.setpropCommandNames[i];
                    if (nm != null && !nm.isEmpty()) {
                        String kid = i < t.setpropKeyIds.length ? t.setpropKeyIds[i] : "";
                        list.add(new Action(ACT_KEY, nm, t, kid));
                    }
                }
            } else if ("return".equals(t.kind)) {
                if (!t.returnCommandName.isEmpty()) {
                    if (t.returnKeyId.isEmpty()) {
                        t.returnKeyId = "X:return:" + System.identityHashCode(t);
                    }
                    list.add(new Action(ACT_KEY, t.returnCommandName, t, t.returnKeyId));
                }
            } else if ("placemark".equals(t.kind)) {
                if (!t.placeMarkerSpec.isEmpty()) {
                    if (t.placeKeyId.isEmpty()) {
                        t.placeKeyId = "X:placemark:" + System.identityHashCode(t);
                    }
                    String label = t.placeCommandName.isEmpty() ? "放置标记" : t.placeCommandName;
                    list.add(new Action(ACT_KEY, label, t, t.placeKeyId));
                }
            } else if ("replace".equals(t.kind)) {
                if (!t.placeMarkerSpec.isEmpty()) {
                    if (t.placeKeyId.isEmpty()) {
                        t.placeKeyId = "X:replace:" + System.identityHashCode(t);
                    }
                    String label = t.placeCommandName.isEmpty() ? "替换棋子" : t.placeCommandName;
                    list.add(new Action(ACT_KEY, label, t, t.placeKeyId));
                }
            } else if ("PROP".equals(t.kind) || "setpieceprop".equals(t.kind)) {
                for (int i = 0; i < t.dynCommandNames.length; i++) {
                    String nm = t.dynCommandNames[i];
                    if (nm != null && !nm.isEmpty()) {
                        String kid = i < t.dynKeyIds.length ? t.dynKeyIds[i] : "";
                        list.add(new Action(ACT_KEY, nm, t, kid));
                    }
                }
            } else if ("globalhotkey".equals(t.kind)) {
                if (!t.globalHotCommandName.isEmpty() && !t.globalHotCommandKeyId.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.globalHotCommandName, t, t.globalHotCommandKeyId));
                }
            } else if ("globalkey".equals(t.kind)) {
                if (!t.gkKeyId.isEmpty() && !t.gkCommandName.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.gkCommandName, t, t.gkKeyId));
                }
            } else if ("translate".equals(t.kind)) {
                if (!t.transKeyId.isEmpty() && !t.transCommandName.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.transCommandName, t, t.transKeyId));
                }
            } else if ("label".equals(t.kind)) {
                if (!t.labelKeyId.isEmpty()) {
                    String lbl = t.labelMenuCommand.isEmpty() ? "修改标签" : t.labelMenuCommand;
                    list.add(new Action(ACT_KEY, lbl, t, t.labelKeyId));
                }
            } else if ("rotate".equals(t.kind)) {
                if (t.rotFacings <= 1) {
                    if (!t.rotSetAngleKeyId.isEmpty() && !t.rotSetAngleText.isEmpty()) {
                        list.add(new Action(ACT_KEY, t.rotSetAngleText, t, t.rotSetAngleKeyId));
                    }
                } else {
                    if (!t.rotCwKeyId.isEmpty() && !t.rotCwText.isEmpty()) {
                        list.add(new Action(ACT_KEY, t.rotCwText, t, t.rotCwKeyId));
                    }
                    if (!t.rotCcwKeyId.isEmpty() && !t.rotCcwText.isEmpty()) {
                        list.add(new Action(ACT_KEY, t.rotCcwText, t, t.rotCcwKeyId));
                    }
                }
                if (!t.rotRndKeyId.isEmpty() && !t.rotRndText.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.rotRndText, t, t.rotRndKeyId));
                }
                if (!t.rotDirectKeyId.isEmpty() && !t.rotDirectText.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.rotDirectText, t, t.rotDirectKeyId));
                }
            } else if ("pivot".equals(t.kind)) {
                if (!t.pivotKeyId.isEmpty() && !t.pivotCommandName.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.pivotCommandName, t, t.pivotKeyId));
                }
                if (!t.pivotKey2Id.isEmpty() && !t.pivotCommand2Name.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.pivotCommand2Name, t, t.pivotKey2Id));
                }
            } else if ("playSound".equals(t.kind)) {
                if (!t.soundKeyId.isEmpty() && !t.soundMenuText.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.soundMenuText, t, t.soundKeyId));
                }
            } else if ("obs".equals(t.kind)) {
                if (!t.obsKeyId.isEmpty() && (!isObscured(t) || canModifyObscured(t))) {
                    String lbl = isObscured(t) ? "揭示" :
                        (t.obsHideCommand == null || t.obsHideCommand.isEmpty() ? "遮挡" : t.obsHideCommand);
                    list.add(new Action(ACT_KEY, lbl, t, t.obsKeyId));
                }
                if (t.obsDisplayStyle == 'P' && !t.obsPeekCommand.isEmpty() && isObscured(t)
                    && !isObscuredToMe(t) && selected) {
                    String pk = t.obsPeekKeyId == null || t.obsPeekKeyId.isEmpty()
                        ? "X:obs:peek:" + System.identityHashCode(t) : t.obsPeekKeyId;
                    list.add(new Action(ACT_KEY, t.obsPeekCommand.isEmpty() ? "查看" : t.obsPeekCommand, t, pk));
                }
                if (!t.obsDealKeyId.isEmpty() && t.obsDealExpr != null && !t.obsDealExpr.isEmpty()
                    && (!isObscuredToMe(t) || "nobody".equals(t.obsObscuredBy))) {
                    list.add(new Action(ACT_KEY, "发牌", t, t.obsDealKeyId));
                }
            } else if ("hide".equals(t.kind)) {
                if (!t.hideKeyId.isEmpty() && !t.hideCommand.isEmpty() && canModifyHidden(t)) {
                    String lbl = (t.hiddenBy != null && !t.hiddenBy.isEmpty()) ? "显示" : t.hideCommand;
                    list.add(new Action(ACT_KEY, lbl, t, t.hideKeyId));
                }
            } else if ("matPiece".equals(t.kind)) {
                if (!t.mcFindKeyId.isEmpty()) {
                    list.add(new Action(ACT_KEY, "寻找/加入垫子", t, t.mcFindKeyId));
                }
                if (!t.mcDetachKeyId.isEmpty() && t.mcMatId != null && !t.mcMatId.isEmpty()) {
                    list.add(new Action(ACT_KEY, "离开垫子", t, t.mcDetachKeyId));
                }
            } else if ("attach".equals(t.kind)) {
                int idx = 0;
                if (t.autoAttach) continue;
                if (!t.attachCommandName.isEmpty()) {
                    String kid = t.attachKeyId == null || t.attachKeyId.isEmpty()
                        ? "X:attach:" + System.identityHashCode(t) + ":a" : t.attachKeyId;
                    list.add(new Action(ACT_KEY, t.attachCommandName, t, kid));
                }
                if (!t.clearAllCommandName.isEmpty()) {
                    String kid = t.clearAllKeyId == null || t.clearAllKeyId.isEmpty()
                        ? "X:attach:" + System.identityHashCode(t) + ":c" : t.clearAllKeyId;
                    list.add(new Action(ACT_KEY, t.clearAllCommandName, t, kid));
                }
                if (!t.clearMatchingCommandName.isEmpty()) {
                    String kid = t.clearMatchingKeyId == null || t.clearMatchingKeyId.isEmpty()
                        ? "X:attach:" + System.identityHashCode(t) + ":m" : t.clearMatchingKeyId;
                    list.add(new Action(ACT_KEY, t.clearMatchingCommandName, t, kid));
                }
            } else if ("table".equals(t.kind)) {
                if (t.tableCommand != null && !t.tableCommand.isEmpty()) {
                    String kid = t.tableKeyId == null || t.tableKeyId.isEmpty()
                        ? "X:table:" + System.identityHashCode(t) : t.tableKeyId;
                    list.add(new Action(ACT_KEY, t.tableCommand, t, kid));
                }
            } else if ("propertysheet".equals(t.kind)) {
                if (t.psMenuName != null && !t.psMenuName.isEmpty()) {
                    String kid = t.psLaunchKeyId == null || t.psLaunchKeyId.isEmpty()
                        ? "X:propertysheet:" + System.identityHashCode(t) : t.psLaunchKeyId;
                    list.add(new Action(ACT_KEY, t.psMenuName, t, kid));
                }
            } else if ("locCommand".equals(t.kind)) {
                if (t.mlKeyId != null && !t.mlKeyId.isEmpty()) {
                    List<Action> locs = new ArrayList<>();
                    addMultiLocationActions(t, locs);
                    if (locs.size() == 1) {
                        list.add(locs.get(0));
                    } else if (locs.size() > 1) {
                        // Keep the action bar compact: one entry opens the location list, like
                        // VASSAL's popup sub-menu rather than creating hundreds of buttons.
                        String menu = t.mlSubMenu != null && !t.mlSubMenu.isEmpty()
                            ? t.mlSubMenu : "选择位置…";
                        Action parent = new Action(ACT_KEY, menu, t, "");
                        parent.children.addAll(locs);
                        list.add(parent);
                    }
                }
            } else if ("info".equals(t.kind)) {
                if (t.infoText != null && !t.infoText.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.infoShow ? "Hide Values" : "Show Values", t, "C:86:128"));
                }
            } else if ("TerrainMapAreaOfEffect".equals(t.kind)) {
                if (t.terrainCommandText != null && !t.terrainCommandText.isEmpty()) {
                    if (t.terrainKeyId == null || t.terrainKeyId.isEmpty()) {
                        t.terrainKeyId = "X:terrain:" + System.identityHashCode(t);
                    }
                    list.add(new Action(ACT_KEY, (t.terrainActive ? "隐藏：" : "") + t.terrainCommandText,
                        t, t.terrainKeyId));
                }
            } else if ("TerrainMapCounterAreaCommand".equals(t.kind)) {
                if (t.terrainCommandText != null && !t.terrainCommandText.isEmpty()) {
                    if (t.terrainKeyId == null || t.terrainKeyId.isEmpty()) {
                        t.terrainKeyId = "X:terrain:" + System.identityHashCode(t);
                    }
                    list.add(new Action(ACT_KEY, t.terrainCommandText, t, t.terrainKeyId));
                }
            } else if ("deselect".equals(t.kind)) {
                if (!t.deselectKeyId.isEmpty() && !t.deselectCommandName.isEmpty()) {
                    list.add(new Action(ACT_KEY, t.deselectCommandName, t, t.deselectKeyId));
                }
            } else if ("AreaOfEffect".equals(t.kind)) {
                if (!t.aoeAlwaysActive) {
                    if (!t.aoeActivateCommand.isEmpty()) {
                        if (t.aoeActivateKeyId.isEmpty()) {
                            t.aoeActivateKeyId = "X:aoe:" + System.identityHashCode(t) + ":m";
                        }
                        list.add(new Action(ACT_KEY, t.aoeActivateCommand, t, t.aoeActivateKeyId));
                    }
                    if (!t.aoeOnMenuText.isEmpty()) {
                        if (t.aoeOnKeyId.isEmpty()) {
                            t.aoeOnKeyId = "X:aoe:" + System.identityHashCode(t) + ":on";
                        }
                        list.add(new Action(ACT_KEY, t.aoeOnMenuText, t, t.aoeOnKeyId));
                    }
                    if (!t.aoeOffMenuText.isEmpty()) {
                        if (t.aoeOffKeyId.isEmpty()) {
                            t.aoeOffKeyId = "X:aoe:" + System.identityHashCode(t) + ":off";
                        }
                        list.add(new Action(ACT_KEY, t.aoeOffMenuText, t, t.aoeOffKeyId));
                    }
                }
            } else if ("footprint".equals(t.kind)) {
                if (!t.trailKeyId.isEmpty()) {
                    String label = t.trailMenuCommand.isEmpty() ? "移动轨迹" : t.trailMenuCommand;
                    list.add(new Action(ACT_KEY, label, t, t.trailKeyId));
                }
                if (!t.trailKeyOnId.isEmpty()) {
                    list.add(new Action(ACT_KEY, "显示轨迹", t, t.trailKeyOnId));
                }
                if (!t.trailKeyOffId.isEmpty()) {
                    list.add(new Action(ACT_KEY, "隐藏轨迹", t, t.trailKeyOffId));
                }
                if (!t.trailKeyClearId.isEmpty()) {
                    list.add(new Action(ACT_KEY, "清除轨迹", t, t.trailKeyClearId));
                }
            }
        }
        if (isRestricted()) {
            list.clear();
            return list;
        }
        if (module != null && module.ocs.present && isOcsPiece()
            && !module.ocs.userCanChange(this)) {
            list.clear();
            return list;
        }
        applyRestrictCommands(list);
        localizeActionLabels(list);
        return list;
    }

    /** VASSAL KeyCommand.getLocalizedMenuText(): Piece.<menu text> -> translation. */
    private void localizeActionLabels(List<Action> list) {
        if (module == null || list == null || list.isEmpty()) return;
        for (Action a : list) {
            if (a == null) continue;
            if (a.label != null && !a.label.isEmpty()) {
                a.label = module.i18n.piece(a.label);
            }
            if (!a.children.isEmpty()) localizeActionLabels(a.children);
        }
    }

    private String mlReplace(String fmt, String name, String zone, String board, String mapName, String x, String y) {
        if (fmt == null) return "";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < fmt.length()) {
            char c = fmt.charAt(i);
            if (c == '$') {
                int j = fmt.indexOf('$', i + 1);
                if (j > i + 1) {
                    String key = fmt.substring(i + 1, j);
                    String val = null;
                    if ("LocationOfCommand".equals(key)) val = name;
                    else if ("ZoneOfCommand".equals(key)) val = zone;
                    else if ("BoardOfCommand".equals(key)) val = board;
                    else if ("MapOfCommand".equals(key)) val = mapName;
                    else if ("XOfCommand".equals(key)) val = x;
                    else if ("YOfCommand".equals(key)) val = y;
                    else if ("pieceName".equals(key) || "BasicName".equals(key)) val = getName();
                    else val = getProperty(key);
                    sb.append(val == null ? "" : val);
                    i = j + 1;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private boolean mlPasses(Trait t, final String name, final String zone, final String board,
                             final String mapName, final String lx, final String ly) {
        if (t.mlFilter == null || t.mlFilter.trim().isEmpty()) return true;
        try {
            Object v = ExprEval.eval(t.mlFilter, this, new ExprEval.Resolver() {
                @Override public String get(String key, GPiece piece) {
                    if ("LocationOfCommand".equals(key)) return name;
                    if ("ZoneOfCommand".equals(key)) return zone;
                    if ("BoardOfCommand".equals(key)) return board;
                    if ("MapOfCommand".equals(key)) return mapName;
                    if ("XOfCommand".equals(key)) return lx;
                    if ("YOfCommand".equals(key)) return ly;
                    String s = piece == null ? null : piece.getProperty(key);
                    return s == null ? "" : s;
                }
            });
            return ExprEval.isTrue(v);
        } catch (Throwable ex) {
            return false;
        }
    }

    private void mlAdd(List<Action> list, Trait t, String name, String zone, String board,
                       String mapName, String lx, String ly) {
        if (!mlPasses(t, name, zone, board, mapName, lx, ly)) return;
        Action a = new Action(ACT_KEY,
            mlReplace(t.mlMenuText, name, zone, board, mapName, lx, ly), t, t.mlKeyId);
        a.locName = name == null ? "" : name;
        a.locZone = zone == null ? "" : zone;
        a.locBoard = board == null ? "" : board;
        a.locMap = mapName == null ? "" : mapName;
        a.locX = lx == null ? "0" : lx;
        a.locY = ly == null ? "0" : ly;
        list.add(a);
    }

    private void addMultiLocationActions(Trait t, List<Action> list) {
        if (module == null) return;
        VmodModule.MapDef current = null;
        if (t.mlCurMapOnly) {
            Trait b = basic();
            if (b != null && b.mapName != null && !b.mapName.isEmpty()) {
                current = module.findMap(b.mapName);
            }
        }
        List<VmodModule.MapDef> maps = new ArrayList<>();
        if (current != null) maps.add(current);
        else if (!t.mlCurMapOnly) maps.addAll(module.maps);
        for (VmodModule.MapDef md : maps) {
            float boardLeft = 0f;
            for (VmodModule.BoardDef bd : md.boards) {
                int[] bsz = module.images.size(bd.image);
                float bw = bsz == null ? 0f : bsz[0];
                if ("locZones".equals(t.mlLocType)) {
                    for (VmodModule.ZoneInfo zi : bd.zoneInfos) {
                        if (zi == null || zi.name == null || zi.name.isEmpty()) continue;
                        float zx = boardLeft + zi.cx;
                        float zy = zi.cy;
                        mlAdd(list, t, zi.name, zi.name, bd.name, md.name,
                            String.valueOf(Math.round(zx)), String.valueOf(Math.round(zy)));
                    }
                } else {
                    List<GridArea> grids = new ArrayList<>();
                    if (bd.backgroundGrid != null) grids.add(bd.backgroundGrid);
                    grids.addAll(bd.zones);
                    for (GridArea g : grids) {
                        if (g == null || g.gridType != GridArea.TYPE_REGION) continue;
                        for (int i = 0; i < g.regionNames.size() && i < g.regions.size(); i++) {
                            String rn = g.regionNames.get(i);
                            if (rn == null || rn.isEmpty()) continue;
                            float[] pt = g.regions.get(i);
                            float rx = boardLeft + (pt != null && pt.length > 0 ? pt[0] : 0f);
                            float ry = pt != null && pt.length > 1 ? pt[1] : 0f;
                            mlAdd(list, t, rn, g.name == null ? "" : g.name, bd.name, md.name,
                                String.valueOf(Math.round(rx)), String.valueOf(Math.round(ry)));
                        }
                    }
                }
                boardLeft += bw;
            }
        }
    }

    public boolean apply(Action a) {
        Trait t = a.trait;
        switch (a.type) {
            case ACT_LAYER_ACTIVATE:
                t.value = -t.value;
                return true;
            case ACT_LAYER_UP: {
                int n = t.nValues();
                if (n == 0) {
                    return false;
                }
                int val = Math.abs(t.value) + 1;
                if (val > n) {
                    val = t.loopLevels ? 1 : n;
                }
                t.value = t.value >= 0 ? val : -val;
                return true;
            }
            case ACT_LAYER_DOWN: {
                int n = t.nValues();
                if (n == 0) {
                    return false;
                }
                int val = Math.abs(t.value) - 1;
                if (val < 1) {
                    val = t.loopLevels ? n : 1;
                }
                t.value = t.value >= 0 ? val : -val;
                return true;
            }
            case ACT_LAYER_RESET: {
                int n = t.nValues();
                if (n == 0) {
                    return false;
                }
                int lvl = 1;
                try {
                    lvl = Integer.parseInt(t.resetLevel.trim());
                } catch (Exception ignored) {
                }
                int av = Math.max(1, Math.min(n, Math.abs(lvl)));
                t.value = lvl > 0 ? av : -av;
                return true;
            }
            case ACT_MOVE_TOGGLE:
                t.hasMoved = !t.hasMoved;
                return true;
            default:
                return false;
        }
    }

    public GPiece cloneForBoard(float dx, float dy) {
        List<Trait> nt = PieceDecoder.decode(module, defText);
        GPiece p = new GPiece(module, defText, nt, x + dx, y + dy);
        p.entryName = entryName;
        for (int i = 0; i < nt.size() && i < traits.size(); i++) {
            Trait a = traits.get(i);
            Trait b = nt.get(i);
            if (!a.kind.equals(b.kind)) {
                continue;
            }
            if ("emb2".equals(a.kind) || "emb1".equals(a.kind)) {
                b.value = a.value;
            } else if ("markmoved".equals(a.kind)) {
                b.hasMoved = a.hasMoved;
            } else if ("mark".equals(a.kind)) {
                b.markerValues = a.markerValues.clone();
            } else if ("footprint".equals(a.kind)) {
                b.trailGlobalVisibility = a.trailGlobalVisibility;
                b.trailLocalVisibility = a.trailLocalVisibility;
                b.trailStartMap = a.trailStartMap;
                b.trailInitialized = a.trailInitialized;
                b.trailEverInitialized = a.trailEverInitialized;
                b.trailLastPointListSize = a.trailLastPointListSize;
                b.trailPoints.clear();
                for (int[] pt : a.trailPoints) {
                    b.trailPoints.add(new int[]{pt[0], pt[1]});
                }
            } else if ("label".equals(a.kind)) {
                b.labelText = a.labelText;
            } else if ("AreaOfEffect".equals(a.kind)) {
                b.aoeActive = a.aoeActive;
                b.aoeLocallyActive = a.aoeLocallyActive;
            } else if ("PROP".equals(a.kind)) {
                b.dynValue = a.dynValue;
            } else if ("rotate".equals(a.kind)) {
                b.rotAngleIndex = a.rotAngleIndex;
                b.rotFreeAngle = a.rotFreeAngle;
            } else if ("obs".equals(a.kind)) {
                b.obsObscuredBy = a.obsObscuredBy;
                b.obsOptions = a.obsOptions;
                b.obsPeeking = false;
            } else if ("hide".equals(a.kind)) {
                b.hiddenBy = a.hiddenBy;
            } else if ("mat".equals(a.kind)) {
                b.matContents.clear();
                b.matContents.addAll(a.matContents);
            } else if ("matPiece".equals(a.kind)) {
                b.mcMatId = a.mcMatId;
            } else if ("attach".equals(a.kind)) {
                b.attachContents.clear();
                b.attachContents.addAll(a.attachContents);
            } else if ("table".equals(a.kind)) {
                b.tableState = a.tableState;
            } else if ("propertysheet".equals(a.kind)) {
                b.psState = a.psState;
            } else if ("restrict".equals(a.kind)) {
                b.restrictedOwner = a.restrictedOwner;
            }
        }
        return p;
    }
}
