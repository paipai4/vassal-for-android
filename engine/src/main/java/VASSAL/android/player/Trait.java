package VASSAL.android.player;

/**
 * One decoded trait of a game piece (in VASSAL's decorator chain).
 * Config fields come from the type string; mutable state lives in this
 * instance as well (one Trait object per piece instance).
 */
public class Trait {
    public String kind = "";          // e.g. "piece", "emb2", "markmoved", "mark"
    public String typeToken = "";     // raw type token (for debugging / future use)
    public String stateToken = "";    // raw state token

    // BasicPiece ("piece")
    public String imageName = "";
    public String commonName = "";
    public String mapName = "null";
    public int basicX;
    public int basicY;
    public String gpId = "0";

    // Embellishment ("emb2"/"emb1")
    public String activateCommand = "";
    public String activateKey = "";
    public String upCommand = "";
    public String upKey = "";
    public String downCommand = "";
    public String downKey = "";
    public String resetCommand = "";
    public String resetLevel = "1";
    public String[] layerImages = new String[0];
    public String[] layerNames = new String[0];
    public String layerName = "";
    public int xOff;
    public int yOff;
    public boolean drawUnderneathWhenSelected;
    public boolean loopLevels = true;
    public boolean alwaysActive = true;
    public boolean followProperty;
    public String propertyName = "";
    public int firstLevelValue = 1;
    public int version;
    public double layerScale = 1.0;
    public String onlyPropertyName = "";
    public String onlyPropertyState = "true";

    // Embellishment command key ids (normalised; see KeyIds in PieceDecoder)
    public String activateKeyId = "";
    public String upKeyId = "";
    public String downKeyId = "";
    public String resetKeyId = "";
    public String rndKeyId = "";

    // MovementMarkable ("markmoved")
    public String movedIcon = "";
    public int movedXOff;
    public int movedYOff;
    public String moveCommand = "";
    public String moveCommandTrue = "";
    public String moveCommandFalse = "";
    public String keyId = "";         // primary command key (markmoved/delete/clone)
    public String keyTrueId = "";
    public String keyFalseId = "";

    // Marker ("mark")
    public String[] markerKeys = new String[0];
    public String[] markerValues = new String[0];

    // Delete / Clone
    public String commandName = "";

    // SendToLocation ("sendto")
    public String sendCommandName = "";
    public String sendKeyId = "";
    public String sendMap = "";
    public String sendBoard = "";
    public String sendX = "0";
    public String sendY = "0";
    public String sendXIndex = "0";
    public String sendYIndex = "0";
    public String sendXOffset = "1";
    public String sendYOffset = "1";
    public String sendPropertyFilter = "";
    public String sendBackCommand = "";
    public String sendBackKeyId = "";
    public String sendDestination = "L";
    public String sendZone = "";
    public String sendRegion = "";
    public String sendGridLocation = "";
    public String backMap = "";
    public int backX;
    public int backY;
    public boolean hasBack;

    // TriggerAction ("macro")
    public String macroCommand = "";
    public String macroKeyId = "";
    public String[] macroWatchKeys = new String[0];
    public String[] macroActionKeys = new String[0];
    public boolean macroLoop = false;

    // ReportState ("report")
    public String[] reportKeys = new String[0];
    public String[] reportCycleDownKeys = new String[0];
    public String[] reportCycleFormats = new String[0];
    public boolean reportNoSuppress;
    public String reportFormat = "";

    // SetGlobalProperty ("setprop")
    public String setpropName = "";
    public String[] setpropCommandNames = new String[0];
    public String[] setpropKeyIds = new String[0];
    public String[] setpropChangers = new String[0];

    // ReturnToDeck ("return")
    public String returnCommandName = "";
    public String returnKeyId = "";
    public String returnDeckId = "";
    public String returnDeckExpr = "";
    public boolean returnDeckSelect = true;

    // PlaceMarker ("placemark")
    public String placeCommandName = "";
    public String placeKeyId = "";
    public String placeMarkerSpec = "";
    public String placeMarkerText = "";
    public String placeXOffset = "0";
    public String placeYOffset = "0";
    public boolean placeMatchRotation;
    public String placeAfterBurnerKeyId = "";
    public int placeGpId;
    public int placePlacement = 1;
    public boolean placeAbove;
    public boolean placeCopyDpsByName;

    // AreaOfEffect ("AreaOfEffect")
    public int aoeColor = 0xFF808080;
    public float aoeAlpha = 0.30f;
    public int aoeRadius = 1;
    public boolean aoeAlwaysActive;
    public boolean aoeActive;
    public boolean aoeLocallyActive;
    public String aoeActivateCommand = "";
    public String aoeActivateKeyId = "";
    public String aoeMapShaderName = "";
    public boolean aoeFixedRadius = true;
    public String aoeRadiusMarker = "";
    public String aoeDescription = "";
    public String aoeName = "";
    public String aoeOnMenuText = "";
    public String aoeOnKeyId = "";
    public String aoeOffMenuText = "";
    public String aoeOffKeyId = "";
    public boolean aoeGloballyVisible = true;

    // DynamicProperty ("PROP")
    public String dynKey = "name";
    public boolean dynNumeric;
    public int dynMin;
    public int dynMax = 100;
    public boolean dynWrap;
    public String dynValue = "";
    public String[] dynCommandNames = new String[0];
    public String[] dynKeyIds = new String[0];
    public String[] dynChangers = new String[0];
    public String dynDescription = "";

    // GlobalHotKey ("globalhotkey")
    public String globalHotCommandName = "";
    public String globalHotCommandKeyId = "";
    public String globalHotTargetKeyId = "";
    public String globalHotDescription = "";

    // Embellishment random action text
    public String embRndText = "";

    // TriggerAction extra loop/filter fields
    public String macroPropertyMatch = "";
    public String macroPreLoopKeyId = "";
    public String macroPostLoopKeyId = "";
    public String macroLoopType = "counted";
    public String macroWhileExpr = "";
    public String macroUntilExpr = "";
    public String macroLoopCount = "1";
    public boolean macroIndex;
    public String macroIndexProperty = "";
    public String macroIndexStart = "1";
    public String macroIndexStep = "1";
    public int macroIndexValue;

    // FreeRotator ("rotate")
    public int rotFacings = 1;
    public int rotAngleIndex;
    public double rotFreeAngle;
    public String rotName = "";
    public String rotDesc = "";
    public String rotSetAngleKeyId = "";
    public String rotSetAngleText = "";
    public String rotCwKeyId = "";
    public String rotCcwKeyId = "";
    public String rotCwText = "";
    public String rotCcwText = "";
    public String rotRndKeyId = "";
    public String rotRndText = "";
    public String rotDirectKeyId = "";
    public String rotDirectText = "";
    public String rotDirectExpr = "";
    public boolean rotDirectFacing = true;

    // Pivot ("pivot")
    public String pivotCommandName = "";
    public String pivotCommand2Name = "";
    public String pivotKeyId = "";
    public String pivotKey2Id = "";
    public int pivotX;
    public int pivotY;
    public boolean pivotFixed = true;
    public double pivotAngle = 90.0;
    public double pivotAngle2 = 270.0;
    public String pivotDesc = "";

    // PlaySound ("playSound")
    public String soundFormat = "";
    public String soundMenuText = "";
    public String soundKeyId = "";
    public String soundDescription = "";
    public boolean soundNoSuppress;

    // CalculatedProperty ("calcProp")
    public String calcName = "";
    public String calcExpr = "";
    public String calcDesc = "";

    // OCS custom counter traits (net.cantab...OCS plugin)
    public int ocsSide = -1;
    public String ocsFactors = "";
    public String ocsDivision = "";
    public boolean ocsLand;
    public String ocsCategory = "";
    public boolean ocsAttackCapable;
    public boolean ocsDefensive;
    public boolean ocsArtillery;
    public boolean ocsHq;
    public boolean ocsDivisionMarker;
    public boolean ocsTransport;
    public boolean ocsReserve;
    public boolean ocsLeader;
    public boolean ocsShip;
    public boolean ocsAircraft;
    public boolean ocsFighter;
    public boolean ocsAirbase;
    public boolean ocsHedgehog;
    public boolean ocsSupply;
    public boolean ocsReplacement;
    public boolean ocsGameMarker;
    public boolean ocsAttackMarker;
    public boolean ocsReplaceCard;
    public boolean ocsOver;
    public boolean ocsUnder;

    /** Rsr-v408 custom traits: raw semicolon state arrays. */
    public String[] rsrState = new String[0];
    public boolean rsrGlobal;
    public boolean rsrTrait;
    public boolean rsrImmob;
    public String rsrDescription = "";

    public boolean isOcs() {
        return ocsCategory != null && !ocsCategory.isEmpty();
    }

    // CounterGlobalKeyCommand ("globalkey")
    public String gkCommandName = "";
    public String gkKeyId = "";
    public String gkGlobalKeyId = "";
    public String gkFilter = "";
    public boolean gkRestrictRange;
    public int gkRange = 1;
    public boolean gkReportSingle = true;
    public boolean gkFixedRange = true;
    public String gkRangeProperty = "";
    public String gkDescription = "";
    public String gkDeckExpr = "-1";
    public String gkTarget = "";
    public boolean gkSuppressSounds;
    public String gkParameters = "";

    // Translate / MoveFixedDistance ("translate")
    public String transCommandName = "";
    public String transKeyId = "";
    public String transXDist = "0";
    public String transYDist = "60";
    public boolean transMoveStack;
    public String transXIndex = "0";
    public String transYIndex = "0";
    public String transXOffset = "0";
    public String transYOffset = "0";
    public String transDesc = "";

    // SetPieceProperty ("setpieceprop") extra fields
    public String sppFilter = "";
    public boolean sppRestrictRange;
    public int sppRange = 1;
    public boolean sppFixedRange = true;
    public String sppRangeProperty = "";
    public boolean sppOverrideConstraints;

    // BasicName ("basicName")
    public String basicNameText = "";

    // Deselect ("deselect;")
    public String deselectCommandName = "";
    public String deselectKeyId = "";
    public String deselectDesc = "";
    public boolean deselectUnstack;
    public String deselectType = "D";

    // Obscurable ("obs")
    public String obsKeyId = "";
    public String obsImage = "";
    public String obsHideCommand = "";
    public char obsDisplayStyle = 'I';
    public String obsDisplayArg = "";
    public String obsMaskName = "?";
    public String obsAccess = "";
    public String obsPeekCommand = "";
    public String obsDescription = "";
    public boolean obsAutoPeek = true;
    public String obsPeekKeyId = "";
    public String obsDealKeyId = "";
    public String obsDealExpr = "";
    public String obsObscuredBy = "";
    public String obsOptions = "";
    public boolean obsPeeking;

    // Hideable ("hide")
    public String hideKeyId = "";
    public String hideCommand = "";
    public int hideBgColor = 0;
    public String hideAccess = "";
    public double hideTransparency = 0.3;
    public String hideDesc = "";
    public boolean hideDisableAutoReportMove;
    public String hiddenBy = "";

    // Mat ("mat") / MatCargo ("matPiece")
    public String matName = "";
    public String matDesc = "";
    public final java.util.List<String> matContents = new java.util.ArrayList<>();
    public String mcDesc = "";
    public boolean mcMaintainFacing = true;
    public int mcDetectX;
    public int mcDetectY;
    public String mcFindKeyId = "";
    public String mcDetachKeyId = "";
    public String mcMatId = "";

    // Attachment ("attach")
    public String attachName = "";
    public String attachDesc = "";
    public String attachCommandName = "";
    public String attachKeyId = "";
    public String clearAllCommandName = "";
    public String clearAllKeyId = "";
    public String attachFilter = "";
    public boolean attachRestrictRange;
    public int attachRange = 1;
    public boolean attachFixedRange = true;
    public String attachRangeProperty = "";
    public String attachDeckExpr = "-1";
    public String attachTarget = "";
    // Decoded GlobalCommandTarget ("Counter" GKC fast-match parameters)
    public boolean gktFastLocation;
    public boolean gktFastProperty;
    public String gktType = "MAP";
    public String gktMap = "";
    public String gktBoard = "";
    public String gktZone = "";
    public String gktLocation = "";
    public String gktDeck = "";
    public String gktX = "0";
    public String gktY = "0";
    public String gktProperty = "";
    public String gktValue = "";
    public String gktCompare = "EQUALS";
    public String gktAttachment = "";
    public String gktAttachmentId = "";
    public String clearMatchingCommandName = "";
    public String clearMatchingKeyId = "";
    public String clearMatchingFilter = "";
    public String onAttach = "nothing";
    public String onDetach = "nothing";
    public String beforeAttach = "clear";
    public boolean allowSelfAttach;
    public boolean autoAttach = true;
    public final java.util.List<String> attachContents = new java.util.ArrayList<>();

    // NonRectangular ("nonRect2" / legacy "nonRect")
    public double nrScale = 1.0;
    public String nrShapeSpec = "";

    // TableInfo ("table")
    public int tableRows = 2;
    public int tableCols = 2;
    public String tableCommand = "";
    public String tableKeyId = "";
    public String tableDesc = "";
    public String tableState = "";

    // PropertySheet ("propertysheet")
    public String psDefinition = "";
    public String psMenuName = "";
    public String psLaunchKeyId = "";
    public int psCommitStyle = 2;
    public String psBgRed = "";
    public String psBgGreen = "";
    public String psBgBlue = "";
    public String psDescription = "";
    public String psState = "";

    // BorderOutline ("border")
    public String borderProp = "";
    public String borderDesc = "";
    public int borderThickness = 2;
    public int borderColor = 0xFFFF0000;
    public String borderProp2 = "";
    public String borderCompare = "AND";

    // AVL custom terrain traits (terrain.TerrainMapAreaOfEffect / TerrainMapCounterAreaCommand)
    public String terrainCommandText = "";
    public String terrainKeyId = "";
    public String terrainShaderName = "";
    public String terrainDesc = "";
    public boolean terrainActive;
    public String terrainFilter = "";
    public boolean terrainPrevShaderVisible;
    public String terrainGlobalKeyId = "";
    public boolean terrainReportSingle = true;
    public int terrainSelectFromDeck = -1;
    // avl.AvlSendToLocation
    public String avlSendCommandName = "";
    public String avlSendKeyId = "";
    public String avlSendMap = "";
    public String avlSendBoard = "";
    public int avlSendX;
    public int avlSendY;
    public String avlBackCommandName = "";
    public String avlBackKeyId = "";
    public boolean avlHasBack;
    public String avlBackMap = "";
    public float avlBackX;
    public float avlBackY;
    // VASL.counters.TextInfo ("info;")
    public String infoText = "";
    public boolean infoShow;

    // Restricted ("restrict")
    public String[] restrictedSides = new String[0];
    public boolean restrictByPlayer;
    public boolean restrictMovement = true;
    public String restrictedDesc = "";
    public String restrictedOwner = "";

    // RestrictCommands ("hideCmd")
    public String restrictCmdName = "";
    public String restrictAction = "Hide";
    public String restrictExpr = "";
    public String[] restrictWatchKeys = new String[0];

    // ActionButton ("button")
    public String abKeyId = "";
    public int abX;
    public int abY;
    public int abW;
    public int abH;
    public String abDesc = "";
    public boolean abLaunchPopupMenu;
    public boolean abUseWholeShape;
    public int abVersion;
    public int[] abPolygon = new int[0];

    // MultiLocationCommand ("locCommand")
    public String mlDesc = "";
    public String mlLocType = "locRegions";
    public String mlFilter = "";
    public String mlMenuText = "$LocationOfCommand$";
    public String mlKeyId = "";
    public boolean mlCurMapOnly = true;
    public String mlSortFormat = "";
    public boolean mlAscending = true;
    public boolean mlNumeric;
    public String mlSubMenu = "";
    public String mlEvalName = "";
    public String mlEvalZone = "";
    public String mlEvalBoard = "";
    public String mlEvalMap = "";
    public String mlEvalX = "0";
    public String mlEvalY = "0";

    // Live state
    public int value = -1;           // emb2 level: >0 active, abs = 1-based level
    public boolean hasMoved;         // markmoved
    public int reportCycleIndex = -1;

    // Movement trail ("footprint")
    public String trailKeyId = "";
    public String trailMenuCommand = "";
    public boolean trailInitiallyVisible;
    public boolean trailGloballyVisible;
    public boolean trailIgnoreSameLocation;
    public int trailCircleRadius = 10;
    public int trailFillColor = 0xFFFFFFFF;
    public int trailLineColor = 0xFF000000;
    public int trailSelectedTransparency = 100;
    public int trailUnselectedTransparency = 50;
    public int trailEdgePointBuffer = 20;
    public int trailEdgeDisplayBuffer = 30;
    public double trailLineWidth = 1.0;
    public String trailKeyOnId = "";
    public String trailKeyOffId = "";
    public String trailKeyClearId = "";
    public boolean trailGlobalVisibility;
    public boolean trailLocalVisibility;
    public String trailStartMap = "";
    public boolean trailInitialized;
    public boolean trailEverInitialized;
    public int trailLastPointListSize;
    public final java.util.List<int[]> trailPoints = new java.util.ArrayList<>();

    // Text label ("label")
    public String labelKeyId = "";
    public String labelMenuCommand = "";
    public int labelFontSize = 10;
    public int labelTextBg = 0x00000000;
    public int labelTextFg = 0xFF000000;
    public char labelVerticalPos = 't';
    public int labelVerticalOffset;
    public char labelHorizontalPos = 'c';
    public int labelHorizontalOffset;
    public char labelVerticalJust = 'b';
    public char labelHorizontalJust = 'c';
    public String labelNameFormat = "$pieceName$ ($label$)";
    public String labelFontFamily = "Dialog";
    public int labelFontStyle;
    public int labelRotateDegrees;
    public String labelPropertyName = "TextLabel";
    public String labelDescription = "";
    public boolean labelAlwaysUseFormat;
    public String labelText = "";

    // Immobilized ("immob")
    public boolean immobNeverSelect;
    public boolean immobNeverMove;
    public boolean immobMoveIfSelected;
    public boolean immobIgnoreGrid;
    public boolean immobCanStack;
    public boolean immobShiftToSelect;
    public boolean immobCtrlToSelect;
    public boolean immobAltToSelect;

    public boolean isLayerActive() {
        return value > 0;
    }

    public int layerIndex() {
        return value - 1;
    }

    public boolean isActiveOnBoard() {
        return alwaysActive || value > 0;
    }

    public boolean canBeActivated() {
        return !alwaysActive;
    }

    public int nValues() {
        return layerImages.length;
    }
}
