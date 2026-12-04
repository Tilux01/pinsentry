package com.pinsentry.sdk;

public final class SecurityPolicy {
    private final RiskLevel level;
    private final PinningMode pinningMode;
    private final boolean backupPinsAllowed;
    private final boolean networkAllowed;
    private final boolean sensitiveOpsAllowed;
    private final boolean stepUpRequired;

    private SecurityPolicy(RiskLevel level, PinningMode mode, boolean backup,
                           boolean network, boolean sensitive, boolean stepUp) {
        this.level = level;
        this.pinningMode = mode;
        this.backupPinsAllowed = backup;
        this.networkAllowed = network;
        this.sensitiveOpsAllowed = sensitive;
        this.stepUpRequired = stepUp;
    }

    public static SecurityPolicy forLevel(RiskLevel level) {
        switch (level) {
            case COMPROMISED:
                return new SecurityPolicy(level, PinningMode.ENFORCE, false, false, false, true);
            case ELEVATED:
                return new SecurityPolicy(level, PinningMode.ENFORCE, false, true, true, true);
            case GUARDED:
                return new SecurityPolicy(level, PinningMode.ENFORCE, true, true, true, false);
            case TRUSTED:
            default:
                return new SecurityPolicy(level, PinningMode.REPORT_ONLY, true, true, true, false);
        }
    }

    public RiskLevel getLevel() { return level; }
    public PinningMode getPinningMode() { return pinningMode; }
    public boolean isBackupPinsAllowed() { return backupPinsAllowed; }
    public boolean isNetworkAllowed() { return networkAllowed; }
    public boolean isSensitiveOpsAllowed() { return sensitiveOpsAllowed; }
    public boolean isStepUpRequired() { return stepUpRequired; }

    public String describe() {
        return "level=" + level.name()
                + " pinning=" + pinningMode.name()
                + " backupPins=" + backupPinsAllowed
                + " network=" + networkAllowed
                + " sensitiveOps=" + sensitiveOpsAllowed
                + " stepUp=" + stepUpRequired;
    }
}
