package com.manageengine.ads.fw.common.search.export;

import com.manageengine.ads.fw.common.export.itext.DefaultExportDataList;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.SearchHandler;
import com.manageengine.ads.fw.common.search.SearchRequest;
import com.manageengine.ads.fw.common.search.adapters.SearchCustomizationAdapter;
import org.json.JSONArray;
import org.json.JSONObject;

public class TableModelDataList extends DefaultExportDataList {
   private SearchRequest searchRequest;

   public TableModelDataList(int id, JSONObject exportDetails) throws Exception {
      super(id, exportDetails);
   }

   @Override
   public JSONArray getNextList() throws Exception {
      JSONArray array = new JSONArray();
      if (this.isTotalCountPresent && this.getTotalCount() < this.startFrom) {
         this.setDataFillCompleted();
         return array;
      } else {
         if (this.searchRequest == null) {
            this.searchRequest = new SearchRequest(this.getExportParams(), null, 1);
         }

         this.searchRequest.setStartIndex(this.startFrom);
         if (!this.searchRequest.getIsLimitRestricted()) {
            this.searchRequest
               .setLimit(
                  this.isTotalCountPresent && this.startFrom + FETCH_LIMIT - 1L > this.getTotalCount()
                     ? this.getTotalCount() - this.startFrom + 1L
                     : FETCH_LIMIT
               );
         }

         SearchHandler searchHandler = new SearchHandler();
         JSONObject result = searchHandler.handle(this.searchRequest, true);
         if (result.has("ROWS")) {
            if (!this.isTotalCountPresent) {
               long count = result.getLong("COUNT");
               SearchCustomizationAdapter searchCustomizationAdapter = SearchDataFactory.getSearchProductCustomizationImpl(false);
               long maxEntries;
               if (searchCustomizationAdapter != null) {
                  maxEntries = searchCustomizationAdapter.getNumOFEntriesToBeExported();
               } else {
                  maxEntries = result.optLong("MAX_ENTRIES_LIMIT", MAX_ENTRIES);
               }

               this.setTotalCount(Math.min(count, maxEntries));
               this.isTotalCountPresent = true;
            }

            array = result.getJSONArray("ROWS");
            if (this.getTotalCount() > this.startFrom + FETCH_LIMIT - 1L) {
               this.startFrom = this.startFrom + FETCH_LIMIT;
            } else {
               this.setDataFillCompleted();
            }

            return array;
         } else {
            this.setDataFillCompleted();
            return array;
         }
      }
   }
}
