package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds a back stack of activities to start together. Parent activities declared in the
 * manifest (parentActivityName) are not read yet, so a "with parent stack" call adds the intent alone.
 */
public class TaskStackBuilder {
    private final ArrayList<Intent> mIntents = new ArrayList<>();
    private final Context mSourceContext;

    private TaskStackBuilder(Context context) { mSourceContext = context; }

    public static TaskStackBuilder create(Context context) { return new TaskStackBuilder(context); }

    public TaskStackBuilder addNextIntent(Intent nextIntent) {
        mIntents.add(nextIntent);
        return this;
    }

    public TaskStackBuilder addNextIntentWithParentStack(Intent nextIntent) { return addNextIntent(nextIntent); }
    public TaskStackBuilder addParentStack(Activity sourceActivity) { return this; }
    public TaskStackBuilder addParentStack(Class<?> sourceActivityClass) { return this; }
    public TaskStackBuilder addParentStack(ComponentName sourceActivityName) { return this; }

    public int getIntentCount() { return mIntents.size(); }
    public Intent editIntentAt(int index) { return mIntents.get(index); }

    public Intent[] getIntents() {
        Intent[] out = new Intent[mIntents.size()];
        for (int i = 0; i < out.length; i++) out[i] = new Intent(mIntents.get(i));
        return out;
    }

    public void startActivities() { startActivities(null); }

    public void startActivities(Bundle options) {
        if (mIntents.isEmpty()) throw new IllegalStateException("No intents added to TaskStackBuilder; cannot startActivities");
        mSourceContext.startActivities(getIntents(), options);
    }

    public PendingIntent getPendingIntent(int requestCode, int flags) { return getPendingIntent(requestCode, flags, null); }

    public PendingIntent getPendingIntent(int requestCode, int flags, Bundle options) {
        if (mIntents.isEmpty()) throw new IllegalStateException("No intents added to TaskStackBuilder; cannot getPendingIntent");
        return PendingIntent.getActivities(mSourceContext, requestCode, getIntents(), flags, options);
    }
}
