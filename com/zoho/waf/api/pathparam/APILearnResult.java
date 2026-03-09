package com.zoho.waf.api.pathparam;

import com.zoho.waf.api.http.WAFAppHttpAPI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class APILearnResult {
   private String learnMethod;
   private Map<String, WAFAppHttpAPI> learnedAPIs;
   private List<String> wrongAPIPaths;

   public void addLearnedAPIs(WAFAppHttpAPI appHttpAPI) {
      if (this.learnedAPIs == null) {
         this.learnedAPIs = new HashMap<>();
      }

      this.learnedAPIs.put(appHttpAPI.getPath(), appHttpAPI);
   }

   public void addWrongAPIPaths(String wrongPath) {
      if (this.wrongAPIPaths == null) {
         this.wrongAPIPaths = new ArrayList<>();
      }

      this.wrongAPIPaths.add(wrongPath);
   }

   public void setLearnMethod(String learnMethod) {
      this.learnMethod = learnMethod;
   }

   public Map<String, WAFAppHttpAPI> getLearnedAPIs() {
      return this.learnedAPIs;
   }

   public List<String> getWrongPath() {
      return this.wrongAPIPaths;
   }

   public String getLearnMethod() {
      return this.learnMethod;
   }
}
