package com.manageengine.ads.fw.db.changedb.password;

public interface ChangeDBPasswordProvider {
   String getEncryptedPassword(String var1) throws Exception;

   String getDecryptedPassword(String var1) throws Exception;
}
