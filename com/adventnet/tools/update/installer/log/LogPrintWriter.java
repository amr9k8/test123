package com.adventnet.tools.update.installer.log;

import java.io.FileOutputStream;
import java.io.PrintWriter;

public class LogPrintWriter extends PrintWriter {
   int lineCount = 0;

   public LogPrintWriter(FileOutputStream fop, boolean autoflush) {
      super(fop, autoflush);
   }

   @Override
   public void println(char[] arr) {
      this.lineCount++;
      super.println(arr);
   }
}
