package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class TabContainers implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(TabContainers.class.getName());

   public JSONObject getDataModel(Long tabId) {
      return this.getDataModel(tabId, false);
   }

   public JSONObject getDataModel(Long tabId, boolean isHeader) {
      JSONObject containerDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSTabVsContainer", "IS_HEADER"), isHeader, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSTabVsContainer", c);
         Iterator<Row> it = dO.getRows("ADSTabVsContainer");

         while (it.hasNext()) {
            JSONObject container = new JSONObject();
            Row conRow = it.next();
            long containerId = (Long)conRow.get("CONTAINER_ID");
            container.put("WIDTH", WidgetsHandler.getContainerAttribute(containerId, "WIDTH"));

            for (String col : conRow.getColumns()) {
               container.put(col, conRow.get(col));
            }

            containerDataModel.put(String.valueOf(container.getLong("PRIORITY_ID")), container);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occured at TabContainers : ", (Throwable)var14);
      }

      return containerDataModel;
   }
}
