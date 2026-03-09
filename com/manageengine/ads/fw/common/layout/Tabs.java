package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.delegation.EndpointInterface;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class Tabs implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(Tabs.class.getName());

   public JSONObject getDataModel(Long layoutId) {
      JSONObject tabDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSLayoutLHS");
         tableList.add("ADSLayoutTabs");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         Iterator<Row> it = dO.getRows("ADSLayoutTabs");

         while (it.hasNext()) {
            JSONObject tab = new JSONObject();
            Row tabRow = it.next();

            for (String col : tabRow.getColumns()) {
               tab.put(col, tabRow.get(col));
            }

            c = new Criteria(Column.getColumn("ADSLayoutLHS", "TAB_ID"), tab.optString("TAB_ID", null), 0);
            Long priorityId = (Long)dO.getRow("ADSLayoutLHS", c).get("PRIORITY_ID");
            tabDataModel.put(priorityId.toString(), tab);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at Tabs : ", (Throwable)var12);
      }

      return tabDataModel;
   }

   public JSONObject getDataModel(Long layoutId, ADSResourceBundle rb) {
      JSONObject tabDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSLayoutLHS");
         tableList.add("ADSLayoutTabs");
         tableList.add("ADSLayoutTabsVsHeaderComponent");
         EndpointInterface endPoint = ObjectFactory.getEndpoint();
         if (endPoint != null) {
            c = endPoint.getAdsLayoutTabsCriteria(tableList, c);
         }

         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
         Iterator<?> it = dO.getRows("ADSLayoutTabs");

         while (it.hasNext()) {
            JSONObject tab = new JSONObject();
            Row tabRow = (Row)it.next();

            for (Object col : tabRow.getColumns()) {
               tab.put(
                  (String)col,
                  ((String)col).equalsIgnoreCase("tab_name") && tabRow.get("IS_TRANSLATION_NEEDED")
                     ? rb.getString(tabRow.get((String)col).toString())
                     : tabRow.get((String)col)
               );
               if (((String)col).equalsIgnoreCase("tab_id")) {
                  tab.put("PRODUCT_NAME", TabsHandler.getTabProductName((Long)tabRow.get((String)col)));
               }
            }

            if (dO.containsTable("ADSLayoutTabsVsHeaderComponent")) {
               Row tabVsHeaderComponentRow = dO.getRow("ADSLayoutTabsVsHeaderComponent", tabRow);
               if (tabVsHeaderComponentRow != null) {
                  for (Object colx : tabVsHeaderComponentRow.getColumns()) {
                     tab.put((String)colx, tabVsHeaderComponentRow.get((String)colx));
                  }
               }
            }

            c = new Criteria(Column.getColumn("ADSLayoutLHS", "TAB_ID"), tab.get("TAB_ID"), 0);
            Long priorityId = (Long)dO.getRow("ADSLayoutLHS", c).get("PRIORITY_ID");
            tabDataModel.put(priorityId.toString(), tab);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception occured at Tabs : ", (Throwable)var16);
      }

      return tabDataModel;
   }
}
