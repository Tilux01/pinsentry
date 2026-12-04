package com.pinsentry.sdk;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PinStore {
    private final Map<String, Pin> pins = new LinkedHashMap<>();
    private final Map<String, Pin> runtime = new LinkedHashMap<>();
    private final Set<String> expectedSignatures = new HashSet<>();
    private final Set<String> trustedInstallers = new HashSet<>();

    private PinStore() {
    }

    public static PinStore empty() {
        PinStore store = new PinStore();
        store.trustedInstallers.add("com.android.vending");
        return store;
    }

    public static PinStore load(Context context, String assetName) {
        PinStore store = empty();
        InputStream input = null;
        try {
            input = context.getAssets().open(assetName);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                out.write(chunk, 0, read);
            }
            store.parse(new JSONObject(out.toString("UTF-8")));
        } catch (Exception ignored) {
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                }
            }
        }
        return store;
    }

    private void parse(JSONObject root) {
        JSONArray signatures = root.optJSONArray("expectedSignatures");
        if (signatures != null) {
            for (int i = 0; i < signatures.length(); i++) {
                String value = signatures.optString(i, "").trim().toLowerCase(Locale.US);
                if (!value.isEmpty()) expectedSignatures.add(value);
            }
        }
        JSONArray installers = root.optJSONArray("trustedInstallers");
        if (installers != null) {
            for (int i = 0; i < installers.length(); i++) {
                String value = installers.optString(i, "").trim();
                if (!value.isEmpty()) trustedInstallers.add(value);
            }
        }
        JSONArray entries = root.optJSONArray("pins");
        if (entries != null) {
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry == null) continue;
                String host = entry.optString("host", "");
                if (host.isEmpty()) continue;
                Pin pin = new Pin(host, entry.optBoolean("includeSubdomains", false),
                        readList(entry.optJSONArray("primary")),
                        readList(entry.optJSONArray("backup")));
                pins.put(host.toLowerCase(Locale.US), pin);
            }
        }
    }

    private List<String> readList(JSONArray array) {
        List<String> values = new ArrayList<>();
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                String value = array.optString(i, "").trim();
                if (!value.isEmpty()) values.add(value);
            }
        }
        return values;
    }

    public List<Pin> all() {
        return Collections.unmodifiableList(new ArrayList<>(pins.values()));
    }

    public Pin forHost(String host) {
        if (host == null) return null;
        String value = host.toLowerCase(Locale.US);
        Pin override = runtime.get(value);
        if (override != null) return override;
        Pin direct = pins.get(value);
        if (direct != null) return direct;
        for (Pin pin : pins.values()) {
            if (pin.matchesHost(value)) return pin;
        }
        return null;
    }

    public void pinOverride(String host, List<String> hashes) {
        if (host == null) return;
        runtime.put(host.toLowerCase(Locale.US),
                new Pin(host, false, hashes, Collections.<String>emptyList()));
    }

    public void clearOverrides() {
        runtime.clear();
    }

    public boolean hasOverrides() {
        return !runtime.isEmpty();
    }

    public Set<String> expectedSignatures() {
        return Collections.unmodifiableSet(expectedSignatures);
    }

    public boolean isTrustedInstaller(String installer) {
        return installer != null && trustedInstallers.contains(installer);
    }
}
