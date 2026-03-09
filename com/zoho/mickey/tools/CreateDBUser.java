package com.zoho.mickey.tools;

import com.adventnet.db.adapter.DBAdapter;
import java.util.Properties;

public interface CreateDBUser {
   /** @deprecated */
   void createUser(DBAdapter var1, String var2, String var3, String var4, String var5, String var6, String var7) throws Exception;

   default void createUser(
      DBAdapter dbAdapter, String url, String superUser, String superUserPassword, String userName, String password, String roleName, Properties properties
   ) throws Exception {
      this.createUser(dbAdapter, url, superUser, superUserPassword, userName, password, roleName);
   }
}
