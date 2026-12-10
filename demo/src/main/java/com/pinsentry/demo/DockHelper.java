package com.pinsentry.demo;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import com.pinsentry.sdk.PinSentry;

final class DockHelper {
    static final int TAB_HOME = 0;
    static final int TAB_CONSOLE = 1;
    static final int TAB_SEND = 2;
    static final int TAB_ACCOUNT = 3;

    private DockHelper() {
    }

    static void bind(final Activity activity, final int activeTab, final boolean authenticated) {
        int[] containerIds = {R.id.dockHome, R.id.dockConsole, R.id.dockSend, R.id.dockAccount};
        int[] iconIds = {R.id.ivDockHome, R.id.ivDockConsole, R.id.ivDockSend, R.id.ivDockAccount};

        for (int i = 0; i < containerIds.length; i++) {
            View container = activity.findViewById(containerIds[i]);
            ImageView icon = (ImageView) activity.findViewById(iconIds[i]);
            if (container == null || icon == null) {
                continue;
            }
            boolean isActive = (i == activeTab);
            container.setBackgroundResource(isActive ? R.drawable.dock_item_active : 0);
            icon.setColorFilter(activity.getColor(isActive ? R.color.text : R.color.heroMuted));

            final int tab = i;
            container.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (tab == activeTab) {
                        return;
                    }
                    if (!authenticated && (tab == TAB_HOME || tab == TAB_SEND)) {
                        Toast.makeText(activity, "Sign in or create an account first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (tab == TAB_HOME) {
                        Intent intent = new Intent(activity, DashboardActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        activity.startActivity(intent);
                        if (!(activity instanceof DashboardActivity)) {
                            activity.finish();
                        }
                    } else if (tab == TAB_CONSOLE) {
                        activity.startActivity(new Intent(activity, ConsoleActivity.class));
                        if (!(activity instanceof DashboardActivity)
                                && !(activity instanceof LoginActivity)
                                && !(activity instanceof SignupActivity)) {
                            activity.finish();
                        }
                    } else if (tab == TAB_SEND) {
                        activity.startActivity(new Intent(activity, TransferActivity.class));
                        if (!(activity instanceof DashboardActivity)) {
                            activity.finish();
                        }
                    } else if (tab == TAB_ACCOUNT) {
                        if (authenticated) {
                            FirebaseRepo.auth().signOut();
                            DemoLedger.resetSession();
                            PinSentry.get().log("AUTH", "SIGN_OUT", "customer session closed from navigation dock");
                            Intent intent = new Intent(activity, LoginActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            activity.startActivity(intent);
                            activity.finish();
                        }
                    }
                }
            });
        }
    }
}
