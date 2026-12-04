package com.pinsentry.sdk;

public final class NetworkResult {
    private final boolean success;
    private final int status;
    private final String body;
    private final String error;
    private final boolean pinFailure;
    private final boolean blocked;

    private NetworkResult(boolean success, int status, String body, String error,
                          boolean pinFailure, boolean blocked) {
        this.success = success;
        this.status = status;
        this.body = body;
        this.error = error;
        this.pinFailure = pinFailure;
        this.blocked = blocked;
    }

    public static NetworkResult ok(int status, String body) {
        return new NetworkResult(true, status, body, null, false, false);
    }

    public static NetworkResult error(String error) {
        return new NetworkResult(false, 0, null, error, false, false);
    }

    public static NetworkResult pinRejected(String error) {
        return new NetworkResult(false, 0, null, error, true, false);
    }

    public static NetworkResult blocked(String error) {
        return new NetworkResult(false, 0, null, error, false, true);
    }

    public boolean isSuccess() { return success; }
    public int getStatus() { return status; }
    public String getBody() { return body; }
    public String getError() { return error; }
    public boolean isPinFailure() { return pinFailure; }
    public boolean isBlocked() { return blocked; }
}
