package android.print;

import java.util.ArrayList;
import java.util.List;

/** The print service. Jobs are refused (they come back failed) until printing reaches the Mac's printers. */
public final class PrintManager {
    /** @hide */
    public PrintManager() {}

    public PrintJob print(String printJobName, PrintDocumentAdapter documentAdapter, PrintAttributes attributes) {
        android.util.Log.w("PrintManager", "printing is not supported yet: " + printJobName);
        return new PrintJob(printJobName);
    }

    public List<PrintJob> getPrintJobs() { return new ArrayList<>(); }
}
