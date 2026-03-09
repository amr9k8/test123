package com.adventnet.tools.update;

import java.util.Map;
import java.util.Properties;

public interface ReadMeHandler {
   void setReadme(String var1, String var2, String... var3);

   String[] getReadme(String... var1);

   Map<ReadMe, Properties> getReadMeVsCriteria();
}
