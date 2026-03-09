package com.manageengine.ads.fw.db.changedb;

import java.util.HashMap;
import org.json.JSONObject;

public interface ChangeDBInterface {
   JSONObject preValidate() throws Exception;

   JSONObject postValidate() throws Exception;

   JSONObject getBundledDBSettings() throws Exception;

   void updateProductFiles(String var1);

   HashMap getPgBundleHashKey();
}
