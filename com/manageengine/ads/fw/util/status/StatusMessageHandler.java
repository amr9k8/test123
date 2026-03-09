package com.manageengine.ads.fw.util.status;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.ResourceBundle;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class StatusMessageHandler {
   private static String defaultModuleClass = "com.manageengine.ads.fw.util.status.DefaultStatusMessage";
   private static HashMap<String, ArrayList<String>> reqParams = new HashMap<>();
   private static DataObject statusDO;
   private static HashSet<Long> hideMessage = new HashSet<>();
   protected static Logger logger = Logger.getLogger("ADSLogger");

   private static void initializeStatus() {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSTabs");
         tableList.add("ADSRoleVsTab");
         tableList.add("ADSStatusMsgModuleVsTab");
         tableList.add("ADSStatusMsgModules");
         tableList.add("ADSStatusMessages");
         tableList.add("ADSStatusBoxes");
         statusDO = CommonUtil.getCachedPersistence().get(tableList, (Criteria)null);
         Criteria c = new Criteria(Column.getColumn("ADSStatusMessages", "REQUEST_PARAM_NAME"), null, 1);
         Iterator<Row> reqParamIt = statusDO.getRows("ADSStatusMessages", c);

         while (reqParamIt.hasNext()) {
            Row reqParamRow = reqParamIt.next();
            String elementId = (String)reqParamRow.get("ELEMENT_ID");
            ArrayList<String> paramsList;
            if (reqParams.containsKey(elementId)) {
               paramsList = reqParams.get(elementId);
            } else {
               paramsList = new ArrayList<>();
            }

            paramsList.add((String)reqParamRow.get("REQUEST_PARAM_NAME"));
            reqParams.put(elementId, paramsList);
         }
      } catch (Exception var6) {
         logger.log(Level.WARNING, "Problem in StatusMessageHandler.initializeStatus");
      }
   }

   public static JSONObject getDataSource(HttpServletRequest request, String tabName) {
      JSONObject statusMessageDetails = new JSONObject();

      try {
         ResourceBundle rb = I18N.getInstance().getBundle(request);
         HashMap<String, TreeMap<Long, TreeMap<Long, JSONObject>>> statusMessageAtPos = new HashMap<>();

         for (String elementId : reqParams.keySet()) {
            for (String reqParamName : reqParams.get(elementId)) {
               if (request.getAttribute(reqParamName) != null) {
                  String message = (String)request.getAttribute(reqParamName);
                  JSONObject msgDetails = getDataSource(reqParamName);
                  if (msgDetails != null) {
                     msgDetails.put("MESSAGE", message);
                     statusMessageDetails.put(elementId, msgDetails);
                  }
                  break;
               }
            }
         }

         Criteria c = new Criteria(Column.getColumn("ADSTabs", "TAB_NAME"), tabName, 0);
         Row adsTabsRow;
         if ((adsTabsRow = statusDO.getRow("ADSTabs", c)) == null) {
            return new JSONObject();
         }

         c = new Criteria(Column.getColumn("ADSStatusMsgModuleVsTab", "TAB_ID"), adsTabsRow.get("TAB_ID"), 0);
         Iterator<Row> statusModuleRows = statusDO.getRows("ADSStatusMsgModules", c);
         if (statusModuleRows != null) {
            while (statusModuleRows.hasNext()) {
               Row statusMessageModulesRow = statusModuleRows.next();
               statusMessageModulesRow.get("MODULE_NAME");
               String moduleClass = (String)statusMessageModulesRow.get("MODULE_CLASS");
               moduleClass = moduleClass == null ? defaultModuleClass : moduleClass;
               Long modulePriority = (Long)statusMessageModulesRow.get("PRIORITY");
               Long moduleId = (Long)statusMessageModulesRow.get("MODULE_ID");
               JSONObject visibleMsgTags = new JSONObject();
               c = new Criteria(Column.getColumn("ADSStatusMessages", "MODULE_ID"), moduleId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSStatusMessages", "REQUEST_PARAM_NAME"), null, 0));
               Iterator<Row> statusMessagesRows = statusDO.getRows("ADSStatusMessages", c);

               while (statusMessagesRows.hasNext()) {
                  Row statusMessageRow = statusMessagesRows.next();
                  String elementId = (String)statusMessageRow.get("ELEMENT_ID");
                  if (!statusMessageDetails.has(elementId)) {
                     Long messageId = (Long)statusMessageRow.get("MESSAGE_ID");
                     if (!hideMessage.contains(messageId)) {
                        Boolean isVisible = (Boolean)statusMessageRow.get("IS_VISIBLE");
                        if (isVisible) {
                           visibleMsgTags.put((String)statusMessageRow.get("MESSAGE_TAG"), rb.getString((String)statusMessageRow.get("MESSAGE")));
                        }
                     }
                  }
               }

               Class classToInvoke = Class.forName(moduleClass.trim());
               StatusMessage productStatusClassObj = (StatusMessage)classToInvoke.newInstance();
               visibleMsgTags = productStatusClassObj.getStatusMsg(request, visibleMsgTags);
               Iterator<String> visibleMsgIt = visibleMsgTags.keys();

               while (visibleMsgIt.hasNext()) {
                  String msgTag = visibleMsgIt.next();
                  c = new Criteria(Column.getColumn("ADSStatusMessages", "MODULE_ID"), moduleId, 0);
                  c = c.and(new Criteria(Column.getColumn("ADSStatusMessages", "MESSAGE_TAG"), msgTag, 0));
                  Row statusMsgRow = statusDO.getRow("ADSStatusMessages", c);
                  if (statusMsgRow != null) {
                     String message = visibleMsgTags.optString(msgTag, null);
                     if (message != null) {
                        JSONObject statusBoxDetails = new JSONObject();
                        fillBoxStyle(statusBoxDetails, (Long)statusMsgRow.get("BOX_ID"));
                        statusBoxDetails.put("MESSAGE_ID", (Long)statusMsgRow.get("MESSAGE_ID"));
                        statusBoxDetails.put("MESSAGE", message);
                        statusBoxDetails.put("ELEMENT_ID", (String)statusMsgRow.get("ELEMENT_ID"));
                        TreeMap<Long, TreeMap<Long, JSONObject>> modulePriorityDetails;
                        if (statusMessageAtPos.containsKey((String)statusMsgRow.get("ELEMENT_ID"))) {
                           modulePriorityDetails = statusMessageAtPos.get((String)statusMsgRow.get("ELEMENT_ID"));
                        } else {
                           modulePriorityDetails = new TreeMap<>();
                        }

                        TreeMap<Long, JSONObject> msgDetails;
                        if (modulePriorityDetails.containsKey(modulePriority)) {
                           msgDetails = modulePriorityDetails.get(modulePriority);
                        } else {
                           msgDetails = new TreeMap<>();
                        }

                        msgDetails.put((Long)statusMsgRow.get("PRIORITY"), statusBoxDetails);
                        modulePriorityDetails.put(modulePriority, msgDetails);
                        statusMessageAtPos.put((String)statusMsgRow.get("ELEMENT_ID"), modulePriorityDetails);
                     }
                  }
               }
            }
         }

         for (String position : statusMessageAtPos.keySet()) {
            TreeMap<Long, TreeMap<Long, JSONObject>> modulePriorityDetailsx = statusMessageAtPos.get(position);
            TreeMap<Long, JSONObject> messageDetails = modulePriorityDetailsx.get(modulePriorityDetailsx.keySet().iterator().next());
            statusMessageDetails.put(position, messageDetails.get(messageDetails.keySet().iterator().next()));
         }

         request.setAttribute("adsStatusMessages", statusMessageDetails);
      } catch (Exception var23) {
         logger.log(Level.WARNING, "Problem in StatusMessageHandler.getDataSource");
      }

      return statusMessageDetails;
   }

   public static void updateStatusMessage(String moduleName, String messageTag, boolean isVisible, boolean isForceUpdate, JSONObject statusParams) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSStatusMsgModules", "MODULE_NAME"), moduleName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSStatusMessages", "MESSAGE_TAG"), messageTag, 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSStatusMessages");
         tableList.add("ADSStatusMsgModules");
         List<String> leftJoinList = new ArrayList<>();
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableList, leftJoinList, c);
         if (!dataObject.containsTable("ADSStatusMessages")) {
            return;
         }

         Row statusMessagesRow = dataObject.getRow("ADSStatusMessages");
         if (statusMessagesRow != null) {
            Long messageId = (Long)statusMessagesRow.get("MESSAGE_ID");
            Boolean dbVisibility = (Boolean)statusMessagesRow.get("IS_VISIBLE");
            if ((!dbVisibility || hideMessage.contains(messageId)) && !isForceUpdate) {
               return;
            }

            statusMessagesRow.set("IS_VISIBLE", isVisible);
            if (statusParams != null) {
               if (statusParams.has("MESSAGE")) {
                  statusMessagesRow.set("MESSAGE", statusParams.get("MESSAGE"));
               }

               if (statusParams.has("BOX_NAME")) {
                  Row statusBoxRow = statusDO.getRow(
                     "ADSStatusBoxes", new Criteria(Column.getColumn("ADSStatusBoxes", "BOX_NAME"), statusParams.get("BOX_NAME"), 0)
                  );
                  if (statusBoxRow != null) {
                     statusMessagesRow.set("BOX_ID", (Long)statusBoxRow.get("BOX_ID"));
                  }
               }
            }

            dataObject.updateRow(statusMessagesRow);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         initializeStatus();
      } catch (Exception var13) {
         logger.log(Level.WARNING, "Problem in StatusMessageHandler.updateStatusMessage");
      }
   }

   public static void hideStatusMessage(Long messageId, Boolean isForceClose) {
      try {
         if (!isForceClose) {
            hideMessage.add(messageId);
         } else {
            UpdateQuery updateQuery = new UpdateQueryImpl("ADSStatusMessages");
            updateQuery.setUpdateColumn("IS_VISIBLE", false);
            Criteria c = new Criteria(Column.getColumn("ADSStatusMessages", "MESSAGE_ID"), messageId, 0);
            updateQuery.setCriteria(c);
            CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
            initializeStatus();
         }
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Problem in StatusMessageHandler.hideStatusMessage");
      }
   }

   public static JSONObject getDataSource(String requestParamName) {
      JSONObject styleDetails = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSStatusMessages", "REQUEST_PARAM_NAME"), requestParamName, 0);
         Iterator<Row> paramRows = statusDO.getRows("ADSStatusMessages", c);
         if (!paramRows.hasNext()) {
            return styleDetails;
         }

         Row statusMsgRow = paramRows.next();
         styleDetails.put("ELEMENT_ID", (String)statusMsgRow.get("ELEMENT_ID"));
         fillBoxStyle(styleDetails, (Long)statusMsgRow.get("BOX_ID"));
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Problem in StatusMessageHandler.getDataSource");
      }

      return styleDetails;
   }

   private static void fillBoxStyle(JSONObject styleDetails, Long boxId) {
      try {
         Row statusBoxRow = statusDO.getRow("ADSStatusBoxes", new Criteria(Column.getColumn("ADSStatusBoxes", "BOX_ID"), boxId, 0));
         if (statusBoxRow != null) {
            styleDetails.put("BOX_NAME", (String)statusBoxRow.get("BOX_NAME"));
            styleDetails.put("BOX_STYLE", statusBoxRow.get("BOX_STYLE"));
            styleDetails.put("BOX_TEMPLATE_NAME", (String)statusBoxRow.get("BOX_TEMPLATE_NAME"));
            styleDetails.put("LHS_ICON_STYLE", (String)statusBoxRow.get("LHS_ICON_STYLE"));
            String closeIconStyle = (String)statusBoxRow.get("CLOSE_ICON_STYLE");
            styleDetails.put("IS_SLIDE_OPEN", (Boolean)statusBoxRow.get("IS_SLIDE_OPEN"));
            if (closeIconStyle != null) {
               styleDetails.put("CLOSE_ICON_STYLE", closeIconStyle);
               styleDetails.put("CLOSE_ACTION_SCRIPT", (String)statusBoxRow.get("CLOSE_ACTION_SCRIPT"));
            }

            styleDetails.put("AUTO_CLOSE", (Long)statusBoxRow.get("AUTO_CLOSE"));
         }
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Problem in StatusMessageHandler.fillBoxStyle");
      }
   }

   static {
      initializeStatus();
   }
}
