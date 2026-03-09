package com.manageengine.ads.fw.globalsearch;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class GlobalSearchDefaultImpl implements GlobalSearchInterface {
   private static final Logger LOGGER = Logger.getLogger(GlobalSearchDefaultImpl.class.getName());

   @Override
   public JSONArray getGlobalSearchData(HttpServletRequest request) {
      new JSONArray();
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, null);
      JSONObject getRequestParameter = new JSONObject(request.getParameter("params"));
      JSONArray tree;
      if (getRequestParameter.has("TAB_BASED_RESULT")) {
         tree = this.getTabBasedTreeList(clientRequestHandler, (String)getRequestParameter.get("TAB_BASED_RESULT"));
      } else {
         tree = this.getSearchTabsTreeList(clientRequestHandler);
      }

      return tree;
   }

   public abstract JSONArray getSearchTabsTreeList(ClientRequestHandler var1);

   public abstract JSONArray getTabBasedTreeList(ClientRequestHandler var1, String var2);

   @Override
   public JSONArray getNewFeatures(Long productId) {
      JSONArray newFeatures = new JSONArray();

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSSearchNewFeatures"));
         SortColumn sortColumn = new SortColumn("ADSSearchNewFeatures", "ORDER", false);
         selectQuery.addSortColumn(sortColumn);
         selectQuery.addSelectColumn(Column.getColumn("ADSSearchNewFeatures", "*"));
         DataObject newFeaturesDO = CommonUtil.getPersistence().get(selectQuery);
         Iterator newFeaturesItr = newFeaturesDO.getRows("ADSSearchNewFeatures");

         while (newFeaturesItr.hasNext()) {
            Row newFeatureRow = (Row)newFeaturesItr.next();
            JSONObject newFeatureObj = new JSONObject();
            newFeatureObj.put("MENU_NAME", newFeatureRow.get("MENU_NAME"));
            newFeatureObj.put("SUBTAB_NAME", newFeatureRow.get("SUBTAB_NAME"));
            newFeatureObj.put("TAB_NAME", newFeatureRow.get("TAB_NAME"));
            newFeatureObj.put("DISPLAY_NAME", newFeatureRow.get("DISPLAY_NAME"));
            newFeatures.put(newFeatureObj);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception while getting new features data for Global search ", (Throwable)var9);
      }

      return newFeatures;
   }
}
