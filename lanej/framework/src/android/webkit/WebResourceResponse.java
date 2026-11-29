package android.webkit;

import java.io.InputStream;
import java.util.Map;

/** A response an app supplies for a request (shouldInterceptRequest). */
public class WebResourceResponse {
    private String mMimeType;
    private String mEncoding;
    private int mStatusCode = 200;
    private String mReasonPhrase = "OK";
    private Map<String, String> mResponseHeaders;
    private InputStream mData;

    public WebResourceResponse(String mimeType, String encoding, InputStream data) {
        mMimeType = mimeType;
        mEncoding = encoding;
        mData = data;
    }

    public WebResourceResponse(String mimeType, String encoding, int statusCode, String reasonPhrase,
            Map<String, String> responseHeaders, InputStream data) {
        this(mimeType, encoding, data);
        setStatusCodeAndReasonPhrase(statusCode, reasonPhrase);
        mResponseHeaders = responseHeaders;
    }

    public void setMimeType(String mimeType) { mMimeType = mimeType; }
    public String getMimeType() { return mMimeType; }
    public void setEncoding(String encoding) { mEncoding = encoding; }
    public String getEncoding() { return mEncoding; }

    public void setStatusCodeAndReasonPhrase(int statusCode, String reasonPhrase) {
        mStatusCode = statusCode;
        mReasonPhrase = reasonPhrase;
    }

    public int getStatusCode() { return mStatusCode; }
    public String getReasonPhrase() { return mReasonPhrase; }
    public void setResponseHeaders(Map<String, String> headers) { mResponseHeaders = headers; }
    public Map<String, String> getResponseHeaders() { return mResponseHeaders; }
    public void setData(InputStream data) { mData = data; }
    public InputStream getData() { return mData; }
}
