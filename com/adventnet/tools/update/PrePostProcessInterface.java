package com.adventnet.tools.update;

import java.util.Properties;

public interface PrePostProcessInterface {
   int install(Properties var1);

   int revert(Properties var1);

   String getErrorMsg();

   Object[] getFilesToModify();

   boolean isFilesToBeBackedUp();
}
