package com.manageengine.ads.fw.common.ldap.ad;

import java.util.ArrayList;
import java.util.Properties;

public interface ADSADListener {
   void addRow(Properties var1);

   boolean isCompleted();

   ArrayList<String> getOUToTriggerFullSync();
}
