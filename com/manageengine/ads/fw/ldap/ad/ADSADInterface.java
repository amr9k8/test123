package com.manageengine.ads.fw.ldap.ad;

import java.util.ArrayList;
import java.util.Properties;

public interface ADSADInterface {
   ArrayList getOjectValueList(Properties var1, String var2, String var3, ArrayList<String> var4);

   String getObjectValue(Properties var1, String var2, String var3, String var4);
}
