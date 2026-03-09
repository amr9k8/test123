package com.manageengine.adssp.server.common;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LHSMenuHandler {
   private static final String REPORTS_TAB_NAME = "REPORTS";
   private static final String ADMIN_TAB_NAME = "ADMIN";
   private static final String CONFIGURATION_TAB_NAME = "CONFIGURATION";
   private static final String LHS_MENU_TABLE = "SSPLHSPanelMenus";
   private static final String SSP_TABS_TABLE = "SSPTabs";
   private static final Logger LOGGER = Logger.getLogger(LHSMenuHandler.class.getName());
   public static final String MENU_VS_REPORT_TABLE_NAME = "SSPMenuVSReports";

   public static void setLHSMenusInSession(HttpServletRequest request) {
      try {
         JSONArray availableTabs = (JSONArray)((Hashtable)request.getSession().getAttribute("ADMP_AAA_DETAILS")).get("AVAILABLE_TABS");

         for (int i = 0; i < availableTabs.length(); i++) {
            JSONObject tabObject = (JSONObject)availableTabs.opt(i);
            String tabId = tabObject.optString("TAB_ID");
            setLHSMenu(tabId, -1, request, null);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "::Exception in setLHSMenusInSession::" + var5.getMessage(), (Throwable)var5);
      }
   }

   public static JSONObject getLHSMenus(HttpServletRequest request, HttpServletResponse response, String tabName) {
      try {
         if (tabName.equalsIgnoreCase("REPORTS")) {
            return getReportLHS(tabName, request, response);
         } else {
            JSONObject dataModel = new JSONObject();
            dataModel.put("MENUS", getMenusFromSession(tabName, request));
            return dataModel;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getLHSMenus", (Throwable)var4);
         return new JSONObject();
      }
   }

   public static JSONObject getReportLHS(String tabName, HttpServletRequest request, HttpServletResponse response) {
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         boolean hideSQAReport = false;
         if (!ADSSPRoleHandler.isDefaultAdmin(loginId) && !ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.SQA_REPORT)) {
            hideSQAReport = true;
         }

         JSONObject dataModel = new JSONObject();
         JSONArray qlmenus = new JSONArray();
         JSONArray menus = getMenusFromSession(tabName, request);

         for (int i = 0; i < menus.length(); i++) {
            JSONObject topMenuObject = menus.getJSONObject(i);
            if (topMenuObject.has("SUB_MENU")) {
               JSONArray subMenu = topMenuObject.getJSONArray("SUB_MENU");

               for (int j = 0; j < subMenu.length(); j++) {
                  JSONObject subMenuEl = subMenu.getJSONObject(j);
                  if (subMenuEl.getInt("DEPTH") < 2) {
                     subMenuEl.put("NO_LOWER_BRANCHES", true);
                  }

                  if (!subMenuEl.optString("MENU_NAME", null).equalsIgnoreCase("Security_QA") || !hideSQAReport) {
                     qlmenus.put(subMenuEl);
                  }
               }
            }
         }

         dataModel.put("QL_MENU", qlmenus);
         menus = new JSONArray();
         JSONArray menusx = getMenusFromSession(tabName, request);

         for (int ix = 0; ix < menusx.length(); ix++) {
            JSONObject topMenuObject = menusx.getJSONObject(ix);
            if (topMenuObject.has("SUB_MENU")) {
               JSONArray subMenu = topMenuObject.getJSONArray("SUB_MENU");

               for (int j = 0; j < subMenu.length(); j++) {
                  JSONObject subMenuElx = subMenu.getJSONObject(j);
                  if (subMenuElx.getInt("DEPTH") < 2) {
                     subMenuElx.put("NO_LOWER_BRANCHES", true);
                  }

                  if (subMenuElx.has("SUB_MENU")) {
                     JSONArray elSubMenu = subMenuElx.getJSONArray("SUB_MENU");
                     elSubMenu = breakArrayIntoBlocks(elSubMenu, 5);
                     subMenuElx.put("SUB_MENU", elSubMenu);
                  }

                  if (!subMenuElx.optString("MENU_NAME", null).equalsIgnoreCase("Security_QA") || !hideSQAReport) {
                     menus.put(subMenuElx);
                  }
               }
            }
         }

         setUIParams(menus);
         dataModel.put("QL_BLOCKED", menus);
         menusx = new JSONArray();
         JSONArray menusxx = getMenusFromSession(tabName, request);

         for (int ixx = 0; ixx < menusxx.length(); ixx++) {
            JSONObject classiObject = menusxx.getJSONObject(ixx);
            if (classiObject.has("SUB_MENU")) {
               JSONArray subMenu = classiObject.getJSONArray("SUB_MENU");
               JSONArray subMenuCopy = new JSONArray();

               for (int j = 0; j < subMenu.length(); j++) {
                  JSONObject subMenuElxx = subMenu.getJSONObject(j);
                  if (subMenuElxx.has("SUB_MENU") && subMenuElxx.getInt("DEPTH") >= 2) {
                     subMenuElxx.remove("SUB_MENU");
                  }

                  if (!subMenuElxx.optString("MENU_NAME", null).equalsIgnoreCase("Security_QA") || !hideSQAReport) {
                     if (subMenuElxx.getString("MENU_NAME").equalsIgnoreCase("endpoint_mfa_usage")) {
                        subMenuElxx.put("MENU_DISPLAY_NAME", "adssp.reports.mfa_report.endpoint_mfa_usage_lhs_menu");
                     } else if (subMenuElxx.getString("MENU_NAME").equalsIgnoreCase("mobile_mfa_usage")) {
                        subMenuElxx.put("MENU_DISPLAY_NAME", "adssp.reports.mfa_report.mobile_mfa_usage_lhs_menu");
                     }

                     subMenuCopy.put(subMenuElxx);
                  }
               }

               classiObject.put("SUB_MENU", subMenuCopy);
            }

            menusx.put(classiObject);
         }

         dataModel.put("TOP_MENU", menusx);
         dataModel.put("DEFAULT_MODEL", menusx.getJSONObject(0).getJSONArray("SUB_MENU").getJSONObject(0).getInt("MENU_ID"));
         return dataModel;
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getReportLHS" + var17.getMessage(), (Throwable)var17);
         return null;
      }
   }

   public static DataObject getLHSMenuDO(String tabName, Long roleId) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPLHSPanelMenus"));
         Join tabJoin = new Join("SSPLHSPanelMenus", "SSPTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2);
         selQuery.addJoin(tabJoin);
         selQuery.addSelectColumn(Column.getColumn("SSPLHSPanelMenus", "*"));
         selQuery.addSelectColumn(Column.getColumn("SSPTabs", "TAB_NAME"));
         Criteria tabCriteria = new Criteria(Column.getColumn("SSPTabs", "TAB_NAME"), tabName, 0, false);
         if (!ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            Join actionIdJoin = new Join("SSPLHSPanelMenus", "ADSSPRolePermissions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2);
            selQuery.addJoin(actionIdJoin);
            tabCriteria = tabCriteria.and(new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), roleId, 0));
         }

         selQuery.setCriteria(tabCriteria);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(selQuery);
         SortColumn sortCol = new SortColumn(Column.getColumn("SSPLHSPanelMenus", "ORDER_PRIORITY"), true);
         dObj.sortRows("SSPLHSPanelMenus", new SortColumn[]{sortCol});
         return dObj;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getLHSMenuDO", (Throwable)var8);
         return null;
      }
   }

   public static HashMap getMenusReports() throws DataAccessException {
      HashMap menusReports = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPMenuVSReports"));
         selQuery.addJoin(new Join("SSPMenuVSReports", "SSPLHSPanelMenus", new String[]{"MENU_ID"}, new String[]{"MENU_ID"}, 2));
         selQuery.addSelectColumn(Column.getColumn("SSPMenuVSReports", "*"));
         DataObject menuVsReportsDO = CommonUtil.getPersistence(new boolean[0]).get(selQuery);
         Iterator menuVsReportIdIterator = menuVsReportsDO.getRows("SSPMenuVSReports");
         menusReports = new HashMap();

         while (menuVsReportIdIterator.hasNext()) {
            Row menuVsReportRows = (Row)menuVsReportIdIterator.next();
            Object reportId = menuVsReportRows.get("REPORT_ID");
            Object menuId = menuVsReportRows.get("MENU_ID");
            menusReports.put(menuId, reportId);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getMenusReports" + var7.getMessage(), (Throwable)var7);
      }

      return menusReports;
   }

   public static Long getReportMenuID(Integer reportId) {
      try {
         Criteria reportIdCriteria = new Criteria(Column.getColumn("SSPMenuVSReports", "REPORT_ID"), reportId, 0);
         return (Long)DBUtil.getColumnValue("SSPMenuVSReports", "MENU_ID", reportIdCriteria, PersistenceFactory.SSPPersistenceBean.Lite);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in getReportMenuID" + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static JSONArray getMenusFromSession(String tabName, HttpServletRequest request) {
      JSONArray fLMenus = new JSONArray();
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      JSONObject lhsMenus = aaaDetails.containsKey("AVAILABLE_LHS_MENUS") ? (JSONObject)aaaDetails.get("AVAILABLE_LHS_MENUS") : new JSONObject();
      if (lhsMenus != null && lhsMenus.has(tabName)) {
         fLMenus = lhsMenus.optJSONArray(tabName);
      }

      return fLMenus;
   }

   public static JSONArray setLHSMenu(String tabName, int depth, HttpServletRequest request, HttpServletResponse response) {
      JSONArray fLMenus = null;

      try {
         HttpSession session = request.getSession();
         Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
         JSONObject lhsMenus = aaaDetails.containsKey("AVAILABLE_LHS_MENUS") ? (JSONObject)aaaDetails.get("AVAILABLE_LHS_MENUS") : new JSONObject();
         JSONArray menusFromSession = getMenusFromSession(tabName, request);
         if (!menusFromSession.isEmpty()) {
            return menusFromSession;
         }

         HashMap menuVsReports = null;
         DataObject dObj = getLHSMenuDO(tabName, ADSSPRoleHandler.getRoleId(request));
         if (tabName.equalsIgnoreCase("REPORTS")) {
            SortColumn sortCol = new SortColumn(Column.getColumn("SSPLHSPanelMenus", "ORDER_PRIORITY"), true);
            dObj.sortRows("SSPLHSPanelMenus", new SortColumn[]{sortCol});
            menuVsReports = getMenusReports();
         }

         fLMenus = getMenuHierarchy(dObj, menuVsReports, tabName, null, depth);
         lhsMenus.putOpt(tabName, fLMenus);
         aaaDetails.put("AVAILABLE_LHS_MENUS", lhsMenus);
         session.setAttribute("ADMP_AAA_DETAILS", aaaDetails);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in setLHSMenu" + var12.getMessage(), (Throwable)var12);
      }

      return fLMenus;
   }

   private static JSONArray getMenuHierarchy(DataObject dObj, HashMap menusReports, String tabName, Long menuId, int toDepth) throws JSONException, DataAccessException {
      return getMenuHierarchy(dObj, menusReports, tabName, menuId, 0, toDepth);
   }

   private static JSONArray getMenuHierarchy(DataObject dObj, HashMap menusReports, String tabName, Long menuId, int currentDepth, int toDepth) throws JSONException, DataAccessException {
      JSONArray fLMenus = null;
      Criteria fLCrit = new Criteria(Column.getColumn("SSPLHSPanelMenus", "PARENT_MENU_ID"), menuId, 0);
      if ((tabName.equalsIgnoreCase("REPORTS") || tabName.equalsIgnoreCase("CONFIGURATION") || tabName.equalsIgnoreCase("ADMIN"))
         && LicenseUtil.isFreeToolModule()) {
         fLCrit = fLCrit.and(new Criteria(Column.getColumn("SSPLHSPanelMenus", "SHOW_IN_FREE_TOOL"), true, 0));
      }

      Iterator<Row> fLIt = dObj.getRows("SSPLHSPanelMenus", fLCrit);

      while (fLIt.hasNext()) {
         JSONObject fLMDetails = new JSONObject();
         if (fLMenus == null) {
            fLMenus = new JSONArray();
         }

         Row fLR = fLIt.next();
         List<String> fLCs = fLR.getColumns();
         Long newMenuId = (Long)fLR.get("MENU_ID");

         for (String column : fLCs) {
            if (fLR.get(column) != null) {
               if (column.equalsIgnoreCase("REPORT_PROFILE_ID") || column.equalsIgnoreCase("TASK_ID")) {
                  fLMDetails.put("MODEL_ID", fLR.get(column));
               }

               if (column.equalsIgnoreCase("QUERY_PARAMS")) {
                  JSONObject jobj = new JSONObject((String)fLR.get(column));
                  fLMDetails.put(column, jobj);
               } else {
                  fLMDetails.put(column, fLR.get(column));
               }
            }

            if (menusReports != null && menusReports.get(newMenuId) != null) {
               fLMDetails.put("REPORT_ID", menusReports.get(newMenuId));
            }
         }

         if (dObj.getRow("SSPLHSPanelMenus", new Criteria(Column.getColumn("SSPLHSPanelMenus", "PARENT_MENU_ID"), newMenuId, 0)) != null
            && (toDepth == -1 || currentDepth < toDepth)) {
            JSONArray subMenu = getMenuHierarchy(dObj, menusReports, tabName, newMenuId, currentDepth + 1, toDepth);
            if (subMenu != null && subMenu.length() > 0) {
               if (subMenu.getJSONObject(0).has("DEPTH")) {
                  fLMDetails.put("DEPTH", subMenu.getJSONObject(0).getInt("DEPTH") + 1);
               } else {
                  fLMDetails.put("DEPTH", 0);
               }

               fLMDetails.put("SUB_MENU", subMenu);
            }
         } else {
            fLMDetails.put("DEPTH", 0);
         }

         fLMDetails.put("LEVEL", currentDepth);
         if (fLMDetails.optString("MENU_NAME", null).equalsIgnoreCase("FILTERED_REPORTS") && fLMDetails.has("SUB_MENU")
            || !fLMDetails.optString("MENU_NAME", null).equalsIgnoreCase("FILTERED_REPORTS") && (fLMDetails.has("SUB_MENU") || fLMDetails.has("LINK_TO"))) {
            fLMenus.put(fLMDetails);
         }
      }

      return fLMenus;
   }

   private static JSONArray breakArrayIntoBlocks(JSONArray qlmenus, int i) throws JSONException {
      JSONArray blockedArray = new JSONArray();
      JSONArray block = null;
      boolean returnOrg = false;
      int j = 0;

      for (int k = 0; j < qlmenus.length(); k++) {
         JSONObject menuObj = qlmenus.getJSONObject(j);
         if (menuObj.has("SUB_MENU")) {
            JSONArray subMenuArr = menuObj.getJSONArray("SUB_MENU");
            subMenuArr = breakArrayIntoBlocks(subMenuArr, i);
            menuObj.put("SUB_MENU", subMenuArr);
            returnOrg = true;
         } else if (k < i) {
            if (block == null) {
               block = new JSONArray();
            }

            block.put(menuObj);
         } else {
            k -= i;
            blockedArray.put(block);
            block = new JSONArray();
            block.put(menuObj);
         }

         j++;
      }

      if (block != null) {
         blockedArray.put(block);
      }

      return returnOrg ? qlmenus : blockedArray;
   }

   private static void setUIParams(JSONArray ql_blocked) throws JSONException {
      for (int i = 0; i < ql_blocked.length(); i++) {
         JSONObject menuObj = ql_blocked.getJSONObject(i);
         if (menuObj.getInt("DEPTH") == 1) {
            JSONArray subMenuArr = menuObj.getJSONArray("SUB_MENU");
            int block_count = subMenuArr.length();
            menuObj.put("BLOCK_COUNT", block_count);
            menuObj.put("MENU_WIDTH", block_count * 3);
            menuObj.put("SUB_MENU_WIDTH", 12 / block_count);
         } else if (menuObj.getInt("DEPTH") > 1) {
            setUIParams(menuObj.getJSONArray("SUB_MENU"));
         }
      }
   }
}
