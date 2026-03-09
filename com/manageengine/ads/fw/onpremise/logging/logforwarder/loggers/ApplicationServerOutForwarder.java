package com.manageengine.ads.fw.onpremise.logging.logforwarder.loggers;

import com.adventnet.mfw.logging.DefaultFormatter;
import com.manageengine.ads.fw.onpremise.logging.logforwarder.SyslogForwardFileConfigHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.logging.Handler;
import java.util.logging.LogRecord;

public class ApplicationServerOutForwarder extends Handler {
   @Override
   public void publish(LogRecord logRecord) {
      DefaultFormatter formatter = new DefaultFormatter();
      String message = formatter.format(logRecord);
      SyslogForwardFileConfigHandler instance = SyslogForwardFileConfigHandler.getInstance();
      ArrayList<?> arr = instance.getForwarderMap();
      if (arr != null) {
         for (HashMap map : arr) {
            if (map.get("IS_ENABLED").equals("true") && map.get("DEBUG_LOGS").equals("true")) {
               HashMap<String, String> msgMap = new HashMap<>();
               msgMap.put("MESSAGE", message);
               instance.initiateForwarding((String)map.get("FORWARDER_NAME"), msgMap, map);
            }
         }
      }
   }

   @Override
   public void flush() {
   }

   @Override
   public void close() throws SecurityException {
   }
}
