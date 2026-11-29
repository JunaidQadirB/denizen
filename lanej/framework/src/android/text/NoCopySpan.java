package android.text;

/** A span that is not copied when the text holding it is copied. */
public interface NoCopySpan {
    /** A NoCopySpan with no other behaviour. */
    class Concrete implements NoCopySpan {
        public Concrete() {}
    }
}
