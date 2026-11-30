package android.view;
/** Opt-in and strictly caller-bound original-window validity. @hide */
interface IR1ScrollCaptureLease {
    boolean isValid();
    void close();
}
