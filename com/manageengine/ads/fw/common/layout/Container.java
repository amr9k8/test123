package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class Container implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(Container.class.getName());

   public JSONObject getDataModel(Long conId) {
      JSONObject containerDataModel = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayoutContainers"));
         selectQuery.addJoin(new Join("ADSLayoutContainers", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1));
         selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSLayoutModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "CONTAINER_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "WIDTH"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "HEIGHT"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "IS_CUSTOMIZABLE"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "ICON_STYLE"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "SHOW_HEADER"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "IS_TRANSLATION_NEEDED"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "IS_DEFAULT"));
         selectQuery.addSelectColumn(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSContainerVsComponent", "MODULE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutModules", "MODULE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutModules", "NAME"));
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), conId, 0);
         selectQuery.setCriteria(c);
         DataObject dO = CommonUtil.getPersistence().get(selectQuery);
         Row conRow = dO.getRow("ADSLayoutContainers");

         for (String col : conRow.getColumns()) {
            containerDataModel.put(col, conRow.get(col));
         }

         Row moduleRow = dO.getRow("ADSLayoutModules");
         if (moduleRow != null) {
            containerDataModel.put("MODULE_NAME", moduleRow.get("NAME"));
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured at Container : ", (Throwable)var10);
      }

      return containerDataModel;
   }

   public static long getContainerId(String conName, long layoutId) {
      long containerId = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_NAME"), conName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), layoutId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSLayoutContainers", c);
         Row r = dataobject.getFirstRow("ADSLayoutContainers");
         containerId = (Long)r.get("CONTAINER_ID");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at Container : ", (Throwable)var8);
      }

      return containerId;
   }
}
