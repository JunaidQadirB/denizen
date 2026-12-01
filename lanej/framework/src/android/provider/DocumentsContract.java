package android.provider;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * The contract between document providers and apps: URI shapes, columns and the calls
 * (createDocument, deleteDocument, ...) that a DocumentsProvider answers. URIs and calls work
 * against providers in this process (the app's own DocumentsProvider). There is no system
 * documents UI or external-storage provider, so system document URIs reach no provider.
 */
public final class DocumentsContract {
    public static final String PROVIDER_INTERFACE = "android.content.action.DOCUMENTS_PROVIDER";
    public static final String EXTRA_INITIAL_URI = "android.provider.extra.INITIAL_URI";
    public static final String EXTRA_EXCLUDE_SELF = "android.provider.extra.EXCLUDE_SELF";
    public static final String EXTRA_LOADING = "loading";
    public static final String EXTRA_INFO = "info";
    public static final String EXTRA_ERROR = "error";
    public static final String EXTRA_PROMPT = "android.provider.extra.PROMPT";
    public static final String EXTRA_ORIENTATION = "android.provider.extra.ORIENTATION";
    public static final String QUERY_ARG_DISPLAY_NAME = "android:query-arg-display-name";
    public static final String QUERY_ARG_MIME_TYPES = "android:query-arg-mime-types";
    public static final String QUERY_ARG_FILE_SIZE_OVER = "android:query-arg-file-size-over";
    public static final String QUERY_ARG_LAST_MODIFIED_AFTER = "android:query-arg-last-modified-after";
    public static final String QUERY_ARG_EXCLUDE_MEDIA = "android:query-arg-exclude-media";
    public static final String ACTION_DOCUMENT_SETTINGS = "android.provider.action.DOCUMENT_SETTINGS";

    static final String PATH_ROOT = "root";
    static final String PATH_RECENT = "recent";
    static final String PATH_DOCUMENT = "document";
    static final String PATH_CHILDREN = "children";
    static final String PATH_SEARCH = "search";
    static final String PATH_TREE = "tree";
    static final String PARAM_QUERY = "query";

    /** @hide Call methods and their extras, as DocumentsProvider.call answers them. */
    public static final String METHOD_CREATE_DOCUMENT = "android:createDocument";
    /** @hide */ public static final String METHOD_RENAME_DOCUMENT = "android:renameDocument";
    /** @hide */ public static final String METHOD_DELETE_DOCUMENT = "android:deleteDocument";
    /** @hide */ public static final String METHOD_COPY_DOCUMENT = "android:copyDocument";
    /** @hide */ public static final String METHOD_MOVE_DOCUMENT = "android:moveDocument";
    /** @hide */ public static final String METHOD_IS_CHILD_DOCUMENT = "android:isChildDocument";
    /** @hide */ public static final String METHOD_REMOVE_DOCUMENT = "android:removeDocument";
    /** @hide */ public static final String METHOD_FIND_DOCUMENT_PATH = "android:findDocumentPath";
    /** @hide */ public static final String EXTRA_URI = "uri";
    /** @hide */ public static final String EXTRA_RESULT = "result";
    /** @hide */ public static final String EXTRA_TARGET_URI = "android.content.extra.TARGET_URI";
    /** @hide */ public static final String EXTRA_PARENT_URI = "parentUri";

    private DocumentsContract() {}

    /** Columns of a document. */
    public static final class Document {
        private Document() {}

        public static final String COLUMN_DOCUMENT_ID = "document_id";
        public static final String COLUMN_MIME_TYPE = "mime_type";
        public static final String COLUMN_DISPLAY_NAME = OpenableColumns.DISPLAY_NAME;
        public static final String COLUMN_SUMMARY = "summary";
        public static final String COLUMN_LAST_MODIFIED = "last_modified";
        public static final String COLUMN_ICON = "icon";
        public static final String COLUMN_FLAGS = "flags";
        public static final String COLUMN_SIZE = OpenableColumns.SIZE;
        public static final String MIME_TYPE_DIR = "vnd.android.document/directory";
        public static final int FLAG_SUPPORTS_THUMBNAIL = 1;
        public static final int FLAG_SUPPORTS_WRITE = 1 << 1;
        public static final int FLAG_SUPPORTS_DELETE = 1 << 2;
        public static final int FLAG_DIR_SUPPORTS_CREATE = 1 << 3;
        public static final int FLAG_DIR_PREFERS_GRID = 1 << 4;
        public static final int FLAG_DIR_PREFERS_LAST_MODIFIED = 1 << 5;
        public static final int FLAG_SUPPORTS_RENAME = 1 << 6;
        public static final int FLAG_SUPPORTS_COPY = 1 << 7;
        public static final int FLAG_SUPPORTS_MOVE = 1 << 8;
        public static final int FLAG_VIRTUAL_DOCUMENT = 1 << 9;
        public static final int FLAG_SUPPORTS_REMOVE = 1 << 10;
        public static final int FLAG_SUPPORTS_SETTINGS = 1 << 11;
        public static final int FLAG_WEB_LINKABLE = 1 << 12;
        public static final int FLAG_PARTIAL = 1 << 13;
        public static final int FLAG_SUPPORTS_METADATA = 1 << 14;
        public static final int FLAG_DIR_BLOCKS_OPEN_DOCUMENT_TREE = 1 << 15;
    }

    /** Columns of a root. */
    public static final class Root {
        private Root() {}

        public static final String COLUMN_ROOT_ID = "root_id";
        public static final String COLUMN_FLAGS = "flags";
        public static final String COLUMN_ICON = "icon";
        public static final String COLUMN_TITLE = "title";
        public static final String COLUMN_SUMMARY = "summary";
        public static final String COLUMN_DOCUMENT_ID = "document_id";
        public static final String COLUMN_AVAILABLE_BYTES = "available_bytes";
        public static final String COLUMN_CAPACITY_BYTES = "capacity_bytes";
        public static final String COLUMN_MIME_TYPES = "mime_types";
        public static final String COLUMN_QUERY_ARGS = "query_args";
        public static final String MIME_TYPE_ITEM = "vnd.android.document/root";
        public static final int FLAG_LOCAL_ONLY = 1 << 1;
        public static final int FLAG_SUPPORTS_CREATE = 1;
        public static final int FLAG_SUPPORTS_RECENTS = 1 << 2;
        public static final int FLAG_SUPPORTS_SEARCH = 1 << 3;
        public static final int FLAG_SUPPORTS_IS_CHILD = 1 << 4;
        public static final int FLAG_SUPPORTS_EJECT = 1 << 5;
        public static final int FLAG_EMPTY = 1 << 6;
    }

    /** A document's path from its root (findDocumentPath). */
    public static final class Path implements android.os.Parcelable {
        private final String mRootId;
        private final List<String> mPath;

        public Path(String rootId, List<String> path) {
            if (path == null || path.isEmpty()) throw new IllegalArgumentException("Path cannot be empty.");
            mRootId = rootId;
            mPath = path;
        }

        public String getRootId() { return mRootId; }
        public List<String> getPath() { return mPath; }

        @Override public int describeContents() { return 0; }
        @Override public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(this); }

        public static final Creator<Path> CREATOR = new Creator<Path>() {
            @Override public Path createFromParcel(android.os.Parcel in) { return (Path) in.readValue(null); }
            @Override public Path[] newArray(int size) { return new Path[size]; }
        };
    }

    // ---------------------------------------------------------------- URIs

    private static Uri.Builder base(String authority) {
        return new Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(authority);
    }

    public static Uri buildRootsUri(String authority) { return base(authority).appendPath(PATH_ROOT).build(); }

    public static Uri buildRootUri(String authority, String rootId) {
        return base(authority).appendPath(PATH_ROOT).appendPath(rootId).build();
    }

    public static Uri buildRecentDocumentsUri(String authority, String rootId) {
        return base(authority).appendPath(PATH_ROOT).appendPath(rootId).appendPath(PATH_RECENT).build();
    }

    public static Uri buildSearchDocumentsUri(String authority, String rootId, String query) {
        return base(authority).appendPath(PATH_ROOT).appendPath(rootId).appendPath(PATH_SEARCH)
                .appendQueryParameter(PARAM_QUERY, query).build();
    }

    public static Uri buildTreeDocumentUri(String authority, String documentId) {
        return base(authority).appendPath(PATH_TREE).appendPath(documentId).build();
    }

    public static Uri buildDocumentUri(String authority, String documentId) {
        return base(authority).appendPath(PATH_DOCUMENT).appendPath(documentId).build();
    }

    public static Uri buildDocumentUriUsingTree(Uri treeUri, String documentId) {
        return base(treeUri.getAuthority()).appendPath(PATH_TREE).appendPath(getTreeDocumentId(treeUri))
                .appendPath(PATH_DOCUMENT).appendPath(documentId).build();
    }

    public static Uri buildChildDocumentsUri(String authority, String parentDocumentId) {
        return base(authority).appendPath(PATH_DOCUMENT).appendPath(parentDocumentId).appendPath(PATH_CHILDREN).build();
    }

    public static Uri buildChildDocumentsUriUsingTree(Uri treeUri, String parentDocumentId) {
        return base(treeUri.getAuthority()).appendPath(PATH_TREE).appendPath(getTreeDocumentId(treeUri))
                .appendPath(PATH_DOCUMENT).appendPath(parentDocumentId).appendPath(PATH_CHILDREN).build();
    }

    /** True for a document URI of a provider in this process (Android also checks the provider). */
    public static boolean isDocumentUri(Context context, Uri uri) {
        if (!isContentUri(uri) || ContentResolver.providerFor(uri) == null) return false;
        List<String> paths = uri.getPathSegments();
        if (paths.size() == 2) return PATH_DOCUMENT.equals(paths.get(0));
        if (paths.size() == 4) return PATH_TREE.equals(paths.get(0)) && PATH_DOCUMENT.equals(paths.get(2));
        return false;
    }

    public static boolean isRootsUri(Context context, Uri uri) { return isRootUri(uri, 1); }
    public static boolean isRootUri(Context context, Uri uri) { return isRootUri(uri, 2); }

    private static boolean isRootUri(Uri uri, int segments) {
        if (!isContentUri(uri)) return false;
        List<String> paths = uri.getPathSegments();
        return paths.size() == segments && PATH_ROOT.equals(paths.get(0));
    }

    public static boolean isTreeUri(Uri uri) {
        List<String> paths = uri.getPathSegments();
        return paths.size() >= 2 && PATH_TREE.equals(paths.get(0));
    }

    private static boolean isContentUri(Uri uri) {
        return uri != null && ContentResolver.SCHEME_CONTENT.equals(uri.getScheme());
    }

    public static String getRootId(Uri rootUri) {
        List<String> paths = rootUri.getPathSegments();
        if (paths.size() >= 2 && PATH_ROOT.equals(paths.get(0))) return paths.get(1);
        throw new IllegalArgumentException("Invalid URI: " + rootUri);
    }

    public static String getDocumentId(Uri documentUri) {
        List<String> paths = documentUri.getPathSegments();
        if (paths.size() >= 2 && PATH_DOCUMENT.equals(paths.get(0))) return paths.get(1);
        if (paths.size() >= 4 && PATH_TREE.equals(paths.get(0)) && PATH_DOCUMENT.equals(paths.get(2))) return paths.get(3);
        throw new IllegalArgumentException("Invalid URI: " + documentUri);
    }

    public static String getTreeDocumentId(Uri documentUri) {
        List<String> paths = documentUri.getPathSegments();
        if (paths.size() >= 2 && PATH_TREE.equals(paths.get(0))) return paths.get(1);
        throw new IllegalArgumentException("Invalid URI: " + documentUri);
    }

    public static String getSearchDocumentsQuery(Uri searchDocumentsUri) {
        return searchDocumentsUri.getQueryParameter(PARAM_QUERY);
    }

    // ---------------------------------------------------------------- calls

    private static Bundle call(ContentResolver resolver, Uri uri, String method, Bundle in) throws FileNotFoundException {
        in.putParcelable(EXTRA_URI, uri);
        try {
            return resolver.call(uri, method, null, in);
        } catch (IllegalArgumentException e) {
            throw new FileNotFoundException("No document provider for " + uri);
        }
    }

    public static Uri createDocument(ContentResolver content, Uri parentDocumentUri, String mimeType, String displayName)
            throws FileNotFoundException {
        Bundle in = new Bundle();
        in.putString(Document.COLUMN_MIME_TYPE, mimeType);
        in.putString(Document.COLUMN_DISPLAY_NAME, displayName);
        Bundle out = call(content, parentDocumentUri, METHOD_CREATE_DOCUMENT, in);
        return out == null ? null : out.getParcelable(EXTRA_URI);
    }

    public static Uri renameDocument(ContentResolver content, Uri documentUri, String displayName)
            throws FileNotFoundException {
        Bundle in = new Bundle();
        in.putString(Document.COLUMN_DISPLAY_NAME, displayName);
        Bundle out = call(content, documentUri, METHOD_RENAME_DOCUMENT, in);
        Uri renamed = out == null ? null : out.getParcelable(EXTRA_URI);
        return renamed != null ? renamed : documentUri;
    }

    public static boolean deleteDocument(ContentResolver content, Uri documentUri) throws FileNotFoundException {
        call(content, documentUri, METHOD_DELETE_DOCUMENT, new Bundle());
        return true;
    }

    public static Uri copyDocument(ContentResolver content, Uri sourceDocumentUri, Uri targetParentDocumentUri)
            throws FileNotFoundException {
        Bundle in = new Bundle();
        in.putParcelable(EXTRA_TARGET_URI, targetParentDocumentUri);
        Bundle out = call(content, sourceDocumentUri, METHOD_COPY_DOCUMENT, in);
        return out == null ? null : out.getParcelable(EXTRA_URI);
    }

    public static Uri moveDocument(ContentResolver content, Uri sourceDocumentUri, Uri sourceParentDocumentUri,
            Uri targetParentDocumentUri) throws FileNotFoundException {
        Bundle in = new Bundle();
        in.putParcelable(EXTRA_PARENT_URI, sourceParentDocumentUri);
        in.putParcelable(EXTRA_TARGET_URI, targetParentDocumentUri);
        Bundle out = call(content, sourceDocumentUri, METHOD_MOVE_DOCUMENT, in);
        return out == null ? null : out.getParcelable(EXTRA_URI);
    }

    public static boolean removeDocument(ContentResolver content, Uri documentUri, Uri parentDocumentUri)
            throws FileNotFoundException {
        Bundle in = new Bundle();
        in.putParcelable(EXTRA_PARENT_URI, parentDocumentUri);
        call(content, documentUri, METHOD_REMOVE_DOCUMENT, in);
        return true;
    }

    public static boolean isChildDocument(ContentResolver content, Uri parentDocumentUri, Uri childDocumentUri)
            throws FileNotFoundException {
        Bundle in = new Bundle();
        in.putParcelable(EXTRA_TARGET_URI, childDocumentUri);
        Bundle out = call(content, parentDocumentUri, METHOD_IS_CHILD_DOCUMENT, in);
        return out != null && out.getBoolean(EXTRA_RESULT);
    }

    public static Path findDocumentPath(ContentResolver content, Uri treeUri) throws FileNotFoundException {
        Bundle out = call(content, treeUri, METHOD_FIND_DOCUMENT_PATH, new Bundle());
        return out == null ? null : out.getParcelable(EXTRA_RESULT);
    }

    /** Thumbnails need a provider's openDocumentThumbnail; none is decoded here. */
    public static android.graphics.Bitmap getDocumentThumbnail(ContentResolver content, Uri documentUri,
            android.graphics.Point size, android.os.CancellationSignal signal) throws FileNotFoundException {
        return null;
    }
}
