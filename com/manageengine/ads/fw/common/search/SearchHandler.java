package com.manageengine.ads.fw.common.search;

import com.manageengine.ads.fw.common.search.adapters.LogSearchDataRetrievalAdapter;
import com.manageengine.ads.fw.common.search.adapters.LogSearchPreprocessAdapter;
import com.manageengine.ads.fw.common.search.datamodel.GraphDataModel;
import com.manageengine.ads.fw.common.search.datamodel.SearchDataModel;
import com.manageengine.ads.fw.common.search.datamodel.TableDataModel;
import com.manageengine.ads.fw.common.search.datamodel.TopLeastDataModel;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import org.json.JSONObject;

public class SearchHandler {
   public SearchDataModel getDataModel(SearchRequest request) {
      switch (request.getRequestType()) {
         case 1:
            return new TableDataModel();
         case 2:
            return new GraphDataModel();
         case 3:
            return new TopLeastDataModel();
         default:
            return null;
      }
   }

   public JSONObject handle(SearchRequest request, boolean... isExportData) throws Exception {
      LogSearchPreprocessAdapter searchImpl = SearchDataFactory.getSearchPreProcessImpl();
      searchImpl.preProcessRequest(request);
      if (SearchUtil.isUsingAlternativeDataSource()) {
         LogSearchDataRetrievalAdapter dataRetrievalAdapter = SearchDataFactory.getSearchDataRetrievalImpl();
         return isExportData.length > 0 && isExportData[0] ? dataRetrievalAdapter.getExportData(request) : dataRetrievalAdapter.getClientData(request);
      } else {
         SearchDataModel model = this.getDataModel(request);
         return isExportData.length > 0 && isExportData[0] ? model.getExportData(request) : model.getClientData(request);
      }
   }
}
