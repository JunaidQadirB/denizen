package android.app;

import android.content.Loader;
import android.os.Bundle;
import android.util.SparseArray;

/**
 * The platform LoaderManager of an Activity or Fragment: loaders run while their owner is
 * started, keep their data across restarts of the owner's views, and report through the
 * callbacks given to initLoader/restartLoader.
 */
public abstract class LoaderManager {
    public interface LoaderCallbacks<D> {
        Loader<D> onCreateLoader(int id, Bundle args);
        void onLoadFinished(Loader<D> loader, D data);
        void onLoaderReset(Loader<D> loader);
    }

    public abstract <D> Loader<D> initLoader(int id, Bundle args, LoaderCallbacks<D> callback);
    public abstract <D> Loader<D> restartLoader(int id, Bundle args, LoaderCallbacks<D> callback);
    public abstract void destroyLoader(int id);
    public abstract <D> Loader<D> getLoader(int id);
    public abstract void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter writer, String[] args);

    public static void enableDebugLogging(boolean enabled) {}

    /** @hide */
    static final class Impl extends LoaderManager {
        private final SparseArray<Info<?>> mLoaders = new SparseArray<>();
        boolean mStarted;

        private final class Info<D> implements Loader.OnLoadCompleteListener<D> {
            final int id;
            final LoaderCallbacks<D> callbacks;
            final Loader<D> loader;
            boolean haveData;
            D data;

            Info(int id, LoaderCallbacks<D> callbacks, Loader<D> loader) {
                this.id = id;
                this.callbacks = callbacks;
                this.loader = loader;
            }

            @Override
            public void onLoadComplete(Loader<D> l, D d) {
                if (mLoaders.get(id) != this) return;
                haveData = true;
                data = d;
                callbacks.onLoadFinished(l, d);
            }

            void destroy() {
                if (haveData) callbacks.onLoaderReset(loader);
                loader.unregisterListener(this);
                loader.reset();
            }
        }

        Impl(boolean started) { mStarted = started; }

        @SuppressWarnings("unchecked")
        @Override
        public <D> Loader<D> initLoader(int id, Bundle args, LoaderCallbacks<D> callback) {
            Info<D> info = (Info<D>) mLoaders.get(id);
            if (info == null) return create(id, args, callback);
            if (info.haveData && mStarted) callback.onLoadFinished(info.loader, info.data);
            return info.loader;
        }

        @SuppressWarnings("unchecked")
        @Override
        public <D> Loader<D> restartLoader(int id, Bundle args, LoaderCallbacks<D> callback) {
            Info<D> old = (Info<D>) mLoaders.get(id);
            if (old != null) {
                mLoaders.remove(id);
                old.destroy();
            }
            return create(id, args, callback);
        }

        private <D> Loader<D> create(int id, Bundle args, LoaderCallbacks<D> callback) {
            Loader<D> loader = callback.onCreateLoader(id, args);
            if (loader == null) throw new IllegalArgumentException("onCreateLoader returned null for id " + id);
            Info<D> info = new Info<>(id, callback, loader);
            mLoaders.put(id, info);
            loader.registerListener(id, info);
            if (mStarted) loader.startLoading();
            return loader;
        }

        @Override
        public void destroyLoader(int id) {
            Info<?> info = mLoaders.get(id);
            if (info != null) {
                mLoaders.remove(id);
                info.destroy();
            }
        }

        @SuppressWarnings("unchecked")
        @Override
        public <D> Loader<D> getLoader(int id) {
            Info<?> info = mLoaders.get(id);
            return info == null ? null : (Loader<D>) info.loader;
        }

        void start() {
            if (mStarted) return;
            mStarted = true;
            for (int i = 0; i < mLoaders.size(); i++) mLoaders.valueAt(i).loader.startLoading();
        }

        void stop() {
            if (!mStarted) return;
            mStarted = false;
            for (int i = 0; i < mLoaders.size(); i++) mLoaders.valueAt(i).loader.stopLoading();
        }

        void destroyAll() {
            for (int i = mLoaders.size() - 1; i >= 0; i--) mLoaders.valueAt(i).destroy();
            mLoaders.clear();
        }

        @Override
        public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter writer, String[] args) {
            writer.print(prefix);
            writer.println("Loaders: " + mLoaders.size());
        }
    }
}
