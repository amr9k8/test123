package com.manageengine.ads.fw.common.table.structure;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSUITableAddOnStructureProvider {
   private static final Logger LOGGER = Logger.getLogger(ADSUITableAddOnStructureProvider.class.getName());

   public static JSONArray getCategoryStructure(String tableName, Locale locale) {
      JSONArray resultArray = new JSONArray();
      String categoryTable = "ADSUITableCategoriesBand";
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(categoryTable));
      selectQuery.addSelectColumn(new Column(null, "*"));
      selectQuery.addJoin(new Join(categoryTable, "ADSUITableFilters", new String[]{"TABLE_FILTER_ID"}, new String[]{"TABLE_FILTER_ID"}, 2));
      selectQuery.addJoin(new Join(categoryTable, "ADSUITableViewsVsCategoriesBand", new String[]{"CATEGORY_BAND_ID"}, new String[]{"CATEGORY_BAND_ID"}, 1));
      selectQuery.addJoin(new Join("ADSUITableFilters", "ADSUITableDetails", new String[]{"TABLE_ID"}, new String[]{"TABLEID"}, 2));
      selectQuery.setCriteria(new Criteria(new Column("ADSUITableDetails", "NAME"), tableName, 0));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn(categoryTable, "ORDER"), true));

      try {
         Persistence persistence = CommonUtil.getPersistence();
         ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
         DataObject doo = persistence.get(selectQuery);
         Iterator it = doo.getRows(categoryTable);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            JSONObject tempObj = new JSONObject();
            tempObj.put("key", row.get("CATEGORY_NAME"));
            tempObj.put("title", row.get("DISPLAY_NAME").toString());
            tempObj.put("value", rb.getString(row.get("DISPLAY_NAME").toString()));
            tempObj.put("class", row.get("ICON_CLASS").toString());
            tempObj.put("component", row.get("UI_COMPONENT").toString());
            tempObj.put("req_url", row.get("REQUEST_URL").toString());
            tempObj.put("req_param", row.get("REQUEST_PARAMETERS").toString());
            tempObj.put("action", row.get("ON_CLICK_FUNCTION").toString());
            tempObj.put("count", -1L);
            tempObj.put("isSelected", false);
            Criteria criteria = new Criteria(Column.getColumn("ADSUITableViewsVsCategoriesBand", "CATEGORY_BAND_ID"), row.get("CATEGORY_BAND_ID"), 0);
            Row mapRow = doo.getRow("ADSUITableViewsVsCategoriesBand", criteria);
            if (mapRow != null) {
               tempObj.put("mapped_view_id", mapRow.get("VIEW_ID"));
            }

            resultArray.put(tempObj);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Category Structure", (Throwable)var13);
      }

      return resultArray;
   }
}
