package com.manageengine.ads.fw.onpremise.logging.logforwarder.loggers;

import com.manageengine.ads.fw.onpremise.logging.logforwarder.SyslogForwardFileConfigHandler;
import java.io.CharArrayWriter;
import java.util.ArrayList;
import java.util.HashMap;
import org.apache.catalina.valves.AccessLogValve;

public class ApplicationAccessLogForwarder extends AccessLogValve {
   public void log(CharArrayWriter message) {
      super.log(message);
      SyslogForwardFileConfigHandler instance = SyslogForwardFileConfigHandler.getInstance();
      ArrayList<?> arr = instance.getForwarderMap();
      if (arr != null) {
         for (HashMap map : arr) {
            if (map.get("IS_ENABLED").equals("true") && map.get("ACCESS_LOGS").equals("true")) {
               HashMap<String, String> msgMap = new HashMap<>();
               msgMap.put("MESSAGE", message.toString());
               instance.initiateForwarding((String)map.get("FORWARDER_NAME"), msgMap, map);
            }
         }
      }
   }
}
