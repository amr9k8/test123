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

public class RHSContainers implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(RHSContainers.class.getName());

   public JSONObject getDataModel(Long layoutId) {
      JSONObject containerDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutRHS", "LAYOUT_ID"), layoutId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSLayoutRHS", c);
         Iterator<Row> it = dO.getRows("ADSLayoutRHS");

         while (it.hasNext()) {
            JSONObject container = new JSONObject();
            Row conRow = it.next();
            long containerId = (Long)conRow.get("CONTAINER_ID");
            container.put("WIDTH", WidgetsHandler.getContainerAttribute(containerId, "WIDTH"));

            for (String col : conRow.getColumns()) {
               container.put(col, conRow.get(col));
            }

            containerDataModel.put(container.optString("PRIORITY_ID"), container);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured at RHSContainers : ", (Throwable)var13);
      }

      return containerDataModel;
   }
}
