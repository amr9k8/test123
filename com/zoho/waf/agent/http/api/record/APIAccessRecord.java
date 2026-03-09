package com.zoho.waf.agent.http.api.record;

import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.logging.Logger;
import org.json.JSONArray;

public class APIAccessRecord {
   private static final Logger LOGGER = Logger.getLogger(APIAccessRecord.class.getName());
   private WAFLocalCacheStore localCatche;
   private Collection<SampleHttpAPIRequest> apiRequestList;

   public APIAccessRecord(WAFLocalCacheStore localCatche) {
      this.localCatche = localCatche;
   }

   public void writeAPIAccessRecordToLocalStore() {
      JSONArray apiRecordArr = new JSONArray();

      for (SampleHttpAPIRequest api : this.apiRequestList) {
         apiRecordArr.put(api.getData(FormatFactory.JSON).getOriginal());
      }

      this.localCatche.storeAPIRecord(apiRecordArr);
   }

   public void addSampleRequest(SampleHttpAPIRequest apiRequest) {
      if (this.apiRequestList == null) {
         this.apiRequestList = new ArrayList<>();
      }

      this.apiRequestList.add(apiRequest);
      if (this.apiRequestList.size() >= 5) {
         this.writeAPIAccessRecordToLocalStore();
         this.apiRequestList.clear();
      }
   }
}
