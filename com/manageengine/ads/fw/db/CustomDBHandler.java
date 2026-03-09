package com.manageengine.ads.fw.db;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class CustomDBHandler {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static void updateCustomDBChanges(boolean isColdStart) throws Exception {
      String filePath = CommonUtil.getProductParamValue("CUSTOM_DB_UPDATE_FILE_PATH", "conf");
      String fileName = "CustomDBUpdate.xml";
      XMLHandler xmlHandler = new XMLHandler(filePath, fileName);
      NodeList nodeLists = xmlHandler.getRootElement().getElementsByTagName("CustomDBUpdateRow");

      for (int i = 0; i < nodeLists.getLength(); i++) {
         String tableName = null;
         String criteriaColumn = null;
         String criteriaValue = null;
         String targetColumn = null;
         String targetOldValue = null;
         String targetNewValue = null;
         boolean onlyOnColdStart = false;
         Node node = nodeLists.item(i);
         NamedNodeMap nodename = ((Element)node).getAttributes();

         for (int j = 0; j < nodename.getLength(); j++) {
            Attr attr = (Attr)nodename.item(j);
            if (attr.getNodeName().equals("TABLE_NAME")) {
               tableName = attr.getNodeValue();
            } else if (attr.getNodeName().equals("CRITERIA_COLUMN")) {
               criteriaColumn = attr.getNodeValue();
            } else if (attr.getNodeName().equals("CRITERIA_VALUE")) {
               criteriaValue = attr.getNodeValue();
            } else if (attr.getNodeName().equals("TARGET_COLUMN")) {
               targetColumn = attr.getNodeValue();
            } else if (attr.getNodeName().equals("TARGET_NEW_VALUE")) {
               targetNewValue = attr.getNodeValue();
            } else if (attr.getNodeName().equals("TARGET_OLD_VALUE")) {
               targetOldValue = attr.getNodeValue();
            } else if (attr.getNodeName().equals("ONLY_ON_COLD_START")) {
               onlyOnColdStart = Boolean.valueOf(attr.getNodeValue());
            }
         }

         if (!onlyOnColdStart || isColdStart) {
            updateValuesInDB(tableName, criteriaColumn, criteriaValue, targetColumn, targetNewValue, targetOldValue);
         }
      }
   }

   public static void updateValuesInDB(
      String tableName, String criteriaColumn, String criteriaValue, String targetColumn, String targetNewValue, String targetOldValue
   ) throws Exception {
      Long uvhValue = DBUtil.getUVHValues(criteriaValue, null);
      criteriaValue = uvhValue != null ? String.valueOf(uvhValue) : criteriaValue;
      Criteria cr = new Criteria(Column.getColumn(tableName, criteriaColumn), criteriaValue, 0, false);
      if (targetOldValue != null) {
         cr = cr.and(new Criteria(Column.getColumn(tableName, targetColumn), targetOldValue, 0, false));
      }

      if (!com.manageengine.ads.fw.common.db.DBUtil.updateColumn(tableName, cr, targetColumn, targetNewValue)) {
         out.log(
            Level.SEVERE, "Custom DB changes failed for: " + tableName + "|" + criteriaColumn + "|" + criteriaValue + "|" + targetColumn + "|" + targetNewValue
         );
      }
   }
}
