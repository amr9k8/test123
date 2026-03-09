package com.zoho.mickey.server;

import com.adventnet.ds.DSUtil;
import com.zoho.mickey.db.RunningQueries;
import com.zoho.sas.container.ThreadInformation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DefaultServerInfoDump implements ServerInfoDump {
   public void dump(String... information) {
      if (information.length == 0) {
         DSUtil.dumpInUseConnections();
         ThreadInformation.takeThreadDump();
         RunningQueries.dumpInformation();
      } else {
         List<String> options = new ArrayList<>(information.length);

         for (String option : information) {
            if (option != null) {
               options.add(option.toLowerCase(Locale.ENGLISH));
            }
         }

         if (options.contains("runningqueries")) {
            RunningQueries.dumpInformation();
         }

         if (options.contains("connection")) {
            DSUtil.dumpInUseConnections();
         }

         if (options.contains("thread")) {
            ThreadInformation.takeThreadDump();
         }
      }
   }
}
