package com.manageengine.ads.fw.onpremise.logging.logforwarder;

import java.util.HashMap;

public interface LogForwardInterface {
   boolean sendMessage(HashMap var1, HashMap var2);

   String formatMessage(HashMap var1, HashMap var2);

   boolean sendMessage(HashMap var1, HashMap var2, Long var3);

   String formatMessage(HashMap var1, HashMap var2, Long var3);
}
