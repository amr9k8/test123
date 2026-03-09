package com.adventnet.start;

import java.util.Properties;

public interface OutputProcesser {
   boolean processOutput(String var1);

   boolean processError(String var1);

   void endStringReached();

   void terminated();

   boolean hasProcessStarted(Properties var1);
}
