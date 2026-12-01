package android.provider;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.Point;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * The base of a document provider. Queries and opens on document URIs are routed to the
 * provider's queryRoots/queryDocument/queryChildDocuments/openDocument, and DocumentsContract's
 * calls to createDocument/renameDocument/deleteDocument and the rest, as Android does. Only
 * this process reaches it: there is no system documents UI.
 */
public abstract class DocumentsProvider extends ContentProvider {
    public DocumentsProvider() {}

    public abstract Cursor queryRoots(String[] projection) throws FileNotFoundException;

    public Cursor queryRecentDocuments(String rootId, String[] projection) throws FileNotFoundException {
        throw new UnsupportedOperationException("Recent not supported");
    }

    public Cursor queryRecentDocuments(String rootId, String[] projection, Bundle queryArgs,
            CancellationSignal signal) throws FileNotFoundException {
        return queryRecentDocuments(rootId, projection);
    }

    public abstract Cursor queryDocument(String documentId, String[] projection) throws FileNotFoundException;

    public abstract Cursor queryChildDocuments(String parentDocumentId, String[] projection, String sortOrder)
            throws FileNotFoundException;

    public Cursor queryChildDocuments(String parentDocumentId, String[] projection, Bundle queryArgs)
            throws FileNotFoundException {
        String sort = queryArgs == null ? null : queryArgs.getString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER);
        return queryChildDocuments(parentDocumentId, projection, sort);
    }

    public Cursor querySearchDocuments(String rootId, String query, String[] projection) throws FileNotFoundException {
        throw new UnsupportedOperationException("Search not supported");
    }

    public abstract ParcelFileDescriptor openDocument(String documentId, String mode, CancellationSignal signal)
            throws FileNotFoundException;

    public AssetFileDescriptor openDocumentThumbnail(String documentId, Point sizeHint, CancellationSignal signal)
            throws FileNotFoundException {
        throw new UnsupportedOperationException("Thumbnails not supported");
    }

    public String createDocument(String parentDocumentId, String mimeType, String displayName)
            throws FileNotFoundException {
        throw new UnsupportedOperationException("Create not supported");
    }

    public String renameDocument(String documentId, String displayName) throws FileNotFoundException {
        throw new UnsupportedOperationException("Rename not supported");
    }

    public void deleteDocument(String documentId) throws FileNotFoundException {
        throw new UnsupportedOperationException("Delete not supported");
    }

    public String copyDocument(String sourceDocumentId, String targetParentDocumentId) throws FileNotFoundException {
        throw new UnsupportedOperationException("Copy not supported");
    }

    public String moveDocument(String sourceDocumentId, String sourceParentDocumentId, String targetParentDocumentId)
            throws FileNotFoundException {
        throw new UnsupportedOperationException("Move not supported");
    }

    public void removeDocument(String documentId, String parentDocumentId) throws FileNotFoundException {
        throw new UnsupportedOperationException("Remove not supported");
    }

    public boolean isChildDocument(String parentDocumentId, String documentId) { return false; }

    public DocumentsContract.Path findDocumentPath(String parentDocumentId, String childDocumentId)
            throws FileNotFoundException {
        throw new UnsupportedOperationException("findDocumentPath not supported.");
    }

    public String getDocumentType(String documentId) throws FileNotFoundException {
        try (Cursor c = queryDocument(documentId, null)) {
            if (c != null && c.moveToFirst()) {
                return c.getString(c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE));
            }
            return null;
        }
    }

    public void ejectRoot(String rootId) { throw new UnsupportedOperationException("Eject not supported"); }

    public String[] getDocumentStreamTypes(String documentId, String mimeTypeFilter) { return null; }

    // ---------------------------------------------------------------- ContentProvider routing

    @Override
    public final Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            List<String> p = uri.getPathSegments();
            if (p.size() == 1 && DocumentsContract.PATH_ROOT.equals(p.get(0))) return queryRoots(projection);
            if (p.size() == 3 && DocumentsContract.PATH_ROOT.equals(p.get(0))) {
                if (DocumentsContract.PATH_RECENT.equals(p.get(2))) return queryRecentDocuments(p.get(1), projection);
                if (DocumentsContract.PATH_SEARCH.equals(p.get(2))) {
                    return querySearchDocuments(p.get(1), DocumentsContract.getSearchDocumentsQuery(uri), projection);
                }
            }
            String last = p.isEmpty() ? null : p.get(p.size() - 1);
            String docId = DocumentsContract.getDocumentId(uri);
            if (DocumentsContract.PATH_CHILDREN.equals(last)) return queryChildDocuments(docId, projection, sortOrder);
            return queryDocument(docId, projection);
        } catch (FileNotFoundException e) {
            android.util.Log.w("DocumentsProvider", "Failed during query", e);
            return null;
        } catch (IllegalArgumentException e) {
            throw new UnsupportedOperationException("Unsupported Uri " + uri);
        }
    }

    @Override
    public final String getType(Uri uri) {
        try {
            List<String> p = uri.getPathSegments();
            if (p.size() == 2 && DocumentsContract.PATH_ROOT.equals(p.get(0))) return DocumentsContract.Root.MIME_TYPE_ITEM;
            return getDocumentType(DocumentsContract.getDocumentId(uri));
        } catch (FileNotFoundException | IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public final Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException("Insert not supported"); }

    @Override
    public final int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Delete not supported");
    }

    @Override
    public final int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Update not supported");
    }

    @Override
    public final ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return openDocument(DocumentsContract.getDocumentId(uri), mode, null);
    }

    @Override
    public final ParcelFileDescriptor openFile(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException {
        return openDocument(DocumentsContract.getDocumentId(uri), mode, signal);
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if (method == null || !method.startsWith("android:") || extras == null) return super.call(method, arg, extras);
        try {
            return callUnchecked(method, extras);
        } catch (FileNotFoundException e) {
            throw new IllegalStateException("Failed call " + method, e);
        }
    }

    private Bundle callUnchecked(String method, Bundle extras) throws FileNotFoundException {
        Uri documentUri = extras.getParcelable(DocumentsContract.EXTRA_URI);
        String authority = documentUri.getAuthority();
        String documentId = DocumentsContract.getDocumentId(documentUri);
        Bundle out = new Bundle();
        switch (method) {
            case DocumentsContract.METHOD_CREATE_DOCUMENT: {
                String newId = createDocument(documentId, extras.getString(DocumentsContract.Document.COLUMN_MIME_TYPE),
                        extras.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME));
                out.putParcelable(DocumentsContract.EXTRA_URI, buildUri(documentUri, authority, newId));
                break;
            }
            case DocumentsContract.METHOD_RENAME_DOCUMENT: {
                String newId = renameDocument(documentId, extras.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME));
                if (newId != null) out.putParcelable(DocumentsContract.EXTRA_URI, buildUri(documentUri, authority, newId));
                break;
            }
            case DocumentsContract.METHOD_DELETE_DOCUMENT:
                deleteDocument(documentId);
                break;
            case DocumentsContract.METHOD_COPY_DOCUMENT: {
                Uri target = extras.getParcelable(DocumentsContract.EXTRA_TARGET_URI);
                String newId = copyDocument(documentId, DocumentsContract.getDocumentId(target));
                if (newId != null) out.putParcelable(DocumentsContract.EXTRA_URI, buildUri(documentUri, authority, newId));
                break;
            }
            case DocumentsContract.METHOD_MOVE_DOCUMENT: {
                Uri parent = extras.getParcelable(DocumentsContract.EXTRA_PARENT_URI);
                Uri target = extras.getParcelable(DocumentsContract.EXTRA_TARGET_URI);
                String newId = moveDocument(documentId, DocumentsContract.getDocumentId(parent),
                        DocumentsContract.getDocumentId(target));
                if (newId != null) out.putParcelable(DocumentsContract.EXTRA_URI, buildUri(documentUri, authority, newId));
                break;
            }
            case DocumentsContract.METHOD_REMOVE_DOCUMENT: {
                Uri parent = extras.getParcelable(DocumentsContract.EXTRA_PARENT_URI);
                removeDocument(documentId, DocumentsContract.getDocumentId(parent));
                break;
            }
            case DocumentsContract.METHOD_IS_CHILD_DOCUMENT: {
                Uri child = extras.getParcelable(DocumentsContract.EXTRA_TARGET_URI);
                out.putBoolean(DocumentsContract.EXTRA_RESULT,
                        isChildDocument(documentId, DocumentsContract.getDocumentId(child)));
                break;
            }
            case DocumentsContract.METHOD_FIND_DOCUMENT_PATH: {
                String parent = DocumentsContract.isTreeUri(documentUri) ? DocumentsContract.getTreeDocumentId(documentUri) : null;
                out.putParcelable(DocumentsContract.EXTRA_RESULT, findDocumentPath(parent, documentId));
                break;
            }
            default:
                throw new UnsupportedOperationException("Method not supported " + method);
        }
        return out;
    }

    private static Uri buildUri(Uri like, String authority, String documentId) {
        return DocumentsContract.isTreeUri(like)
                ? DocumentsContract.buildDocumentUriUsingTree(like, documentId)
                : DocumentsContract.buildDocumentUri(authority, documentId);
    }
}
