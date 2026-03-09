package com.adventnet.sym.adsm.common.server.util;

import java.sql.ResultSet;
import java.util.Hashtable;

public interface QueryGenerator {
   String generateQuery(String var1, Hashtable var2) throws Exception;

   String getNavigationQuery(String var1, int var2, int var3);

   String getPreviousAttemptQuery(ResultSet var1, String var2);

   String moveOrRenameQuery(String var1, String var2);
}
