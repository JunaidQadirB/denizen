package android.text;

/** A CharSequence that copies ranges into arrays quickly. */
public interface GetChars extends CharSequence {
    void getChars(int start, int end, char[] dest, int destoff);
}
