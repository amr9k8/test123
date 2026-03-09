package com.manageengine.ads.fw.common.table.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UITableUtil {
   private static final Logger LOGGER = Logger.getLogger(UITableUtil.class.getName());

   public static Long getUITableID(String tableName) {
      try {
         Criteria tableCrit = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSUITableDetails", tableCrit);
         return (Long)dataObject.getFirstValue("ADSUITableDetails", "TABLEID");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while fetching tableId for {0}", tableName);
         return null;
      }
   }
}
