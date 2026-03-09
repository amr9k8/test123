package com.adventnet.sym.adsm.common.server.mysql;

import java.util.Hashtable;

public interface QueryGenerator {
   String generateQuery(String var1, Hashtable var2) throws Exception;

   String getNavigationQuery(String var1, int var2, int var3, String var4);

   String moveOrRenameQuery(String var1, String var2);
}
