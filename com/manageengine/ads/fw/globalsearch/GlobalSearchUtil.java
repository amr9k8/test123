package com.manageengine.ads.fw.globalsearch;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.delegation.role.UserDelegationObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class GlobalSearchUtil {
   public static SelectQuery globalSearchActionsQuery() throws DataAccessException {
      SelectQueryImpl query = new SelectQueryImpl(Table.getTable("ADSActions"));
      query.addJoin(new Join("ADSActions", "ADSActionVsEmberResource", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
      query.addJoin(new Join("ADSActionVsEmberResource", "ADSEmberResource", new String[]{"RESOURCE_ID"}, new String[]{"RESOURCE_ID"}, 1));
      query.addJoin(new Join("ADSEmberResource", "ADSSearchEmberResource", new String[]{"RESOURCE_ID"}, new String[]{"RESOURCE_ID"}, 1));
      query.addSelectColumn(Column.getColumn("ADSActions", "*"));
      query.addSelectColumn(Column.getColumn("ADSEmberResource", "*"));
      query.addSelectColumn(Column.getColumn("ADSActionVsEmberResource", "*"));
      query.addSelectColumn(Column.getColumn("ADSSearchEmberResource", "*"));
      return query;
   }

   public static void getGlobalSearchTabActions(
      Long userId,
      Iterator tabActionItr,
      DataObject resourcesDO,
      JSONArray resultArray,
      String tabName,
      ADSResourceBundle rb,
      UserDelegationObject userDelegationObject
   ) throws Exception {
      if (tabActionItr.hasNext()) {
         while (tabActionItr.hasNext()) {
            Row actionRow = (Row)tabActionItr.next();
            Long actionID = (Long)actionRow.get("ACTION_ID");
            if (userDelegationObject.isActionAllowed(actionID)) {
               JSONObject actionObject = new JSONObject();
               String actionDisplayName = (String)actionRow.get("DISPLAY_NAME");
               actionDisplayName = rb.getString(actionDisplayName);
               actionObject.put("DISPLAYNAME", actionDisplayName);
               actionObject.put("TYPE", "CATEGORY");
               Iterator actionVsResource = resourcesDO.getRows("ADSActionVsEmberResource", actionRow);
               Boolean isGSResource = Boolean.FALSE;
               JSONArray resourceArray = new JSONArray();

               while (actionVsResource.hasNext()) {
                  Row actionVsResourceRow = (Row)actionVsResource.next();
                  Row resourcesRow = resourcesDO.getRow("ADSEmberResource", actionVsResourceRow);
                  Iterator gsResourcesItr = resourcesDO.getRows("ADSSearchEmberResource", resourcesRow);

                  while (gsResourcesItr.hasNext()) {
                     Row gsResourcesRow = (Row)gsResourcesItr.next();
                     isGSResource = Boolean.TRUE;
                     JSONObject resourceObject = new JSONObject();
                     String resourceName = (String)resourcesRow.get("RESOURCE_NAME");
                     resourceObject.put("LINKTO", resourceName);
                     resourceObject.put("MODELID", actionID);
                     resourceObject.put("TYPE", "CHILDMENU");
                     resourceObject.put("SEARCH_TAG", actionDisplayName);
                     resourceObject.put("DISPLAYNAME", rb.getString((String)gsResourcesRow.get("DISPLAY_NAME")));
                     resourceObject.put("NAME", gsResourcesRow.get("RESOURCE_NAME"));
                     resourceArray.put(resourceObject);
                  }
               }

               if (isGSResource) {
                  actionObject.put("LIST", resourceArray);
                  resultArray.put(actionObject);
               }

               Iterator childActionsItr = resourcesDO.getRows("ADSActions", new Criteria(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), actionID, 0));
               getGlobalSearchTabActions(userId, childActionsItr, resourcesDO, resultArray, tabName, rb, userDelegationObject);
            }
         }
      }
   }
}
