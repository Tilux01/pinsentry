package com.pinsentry.demo;

import android.app.Application;

import com.pinsentry.sdk.PinSentry;

public class DemoApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        PinSentry.init(this, null);
    }
}
