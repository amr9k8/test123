package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ContainerMenus implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(ContainerMenus.class.getName());

   public JSONObject getDataModel(Long conId, ADSResourceBundle rb) {
      JSONObject menuDataModel = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMenu"));
         Criteria containerVsMenuCriteria = new Criteria(Column.getColumn("ADSContainerVsMenu", "CONTAINER_ID"), conId, 0);
         Join tableJoin = new Join("ADSMenu", "ADSContainerVsMenu", containerVsMenuCriteria, 1);
         selectQuery.addJoin(tableJoin);
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "MENU_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "DISPLAY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "DESCRIPTION"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "ICON_STYLE"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "TOOL_TIP_TEXT"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "ONCLICK_FUNC"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "PRIORITY_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMenu", "IS_DEFAULT"));
         selectQuery.addSelectColumn(Column.getColumn("ADSContainerVsMenu", "CONTAINER_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSContainerVsMenu", "MENU_ID"));
         DataObject dO = CommonUtil.getPersistence().get(selectQuery);
         Iterator<Row> mappedContainers = dO.getRows("ADSContainerVsMenu");
         if (mappedContainers.hasNext()) {
            ArrayList<String> existingMenu = new ArrayList<>();

            while (mappedContainers.hasNext()) {
               JSONObject menu = new JSONObject();
               Row row = mappedContainers.next();
               Criteria rowCriteria = new Criteria(Column.getColumn("ADSMenu", "MENU_ID"), row.get("MENU_ID"), 0);
               Row menuRow = dO.getRow("ADSMenu", rowCriteria);

               for (String col : menuRow.getColumns()) {
                  menu.put(col, col.equalsIgnoreCase("DISPLAY_NAME") ? rb.getString((String)menuRow.get(col)) : menuRow.get(col));
               }

               menuDataModel.put(menu.get("PRIORITY_ID").toString(), menu);
               existingMenu.add(menu.get("NAME").toString());
            }

            Criteria menuCriteria = new Criteria(Column.getColumn("ADSMenu", "IS_DEFAULT"), true, 0);
            Iterator<Row> containerVsMenu = dO.getRows("ADSMenu", menuCriteria);

            while (containerVsMenu.hasNext()) {
               JSONObject defaultMenu = new JSONObject();
               Row menuRow = containerVsMenu.next();
               List<String> columns = menuRow.getColumns();
               if (!existingMenu.contains((String)menuRow.get("NAME"))
                  && ((LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS")).isMenuAvailable((String)menuRow.get("NAME"))) {
                  for (String col : columns) {
                     defaultMenu.put(col, col.equalsIgnoreCase("DISPLAY_NAME") ? rb.getString((String)menuRow.get(col)) : menuRow.get(col));
                  }

                  menuDataModel.put(defaultMenu.get("PRIORITY_ID").toString(), defaultMenu);
               }
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occured at ContainerMenus : ", (Throwable)var17);
      }

      return menuDataModel;
   }
}
