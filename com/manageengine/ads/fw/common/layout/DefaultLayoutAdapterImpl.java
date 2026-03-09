package com.manageengine.ads.fw.common.layout;

import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class DefaultLayoutAdapterImpl implements LayoutAdapter {
   private static final Logger LOGGER = Logger.getLogger(DefaultLayoutAdapterImpl.class.getName());

   @Override
   public void preProcessLayout(JSONObject layoutParams) {
   }

   @Override
   public void postProcessLayout(JSONObject layoutParams) {
   }

   @Override
   public void preProcessContainers(JSONObject containerParams) {
   }

   @Override
   public void postProcessContainers(JSONObject containerParams) {
   }

   @Override
   public void preProcessComponent(JSONObject componentParams) {
   }

   @Override
   public void postProcessComponent(JSONObject componentParams) {
   }

   @Override
   public boolean isTabVsTemplateMappingNeeded() {
      return false;
   }

   @Override
   public boolean isLoadLayoutAuthorised(JSONObject layoutParams, HttpServletRequest request, HttpServletResponse response) {
      boolean isLoadLayoutAuthorised = true;
      Long layoutId = CustomizationHandler.getLayoutId(layoutParams.getLong("userId"));
      long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
      if (loginLayoutId == -1L) {
         isLoadLayoutAuthorised = false;
         LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
         CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
         return isLoadLayoutAuthorised;
      } else {
         String layoutName = layoutParams.optString("layoutName", null);
         Long userId = UserHandler.getUserId();
         if (layoutName != null
            && !layoutName.isEmpty()
            && !LayoutUtil.isLayoutNameMatches(userId, layoutName)
            && !LayoutUtil.isLayoutNameFromComplianceRequest(layoutName)) {
            isLoadLayoutAuthorised = false;
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
         }

         return isLoadLayoutAuthorised;
      }
   }

   @Override
   public boolean isLoadContainersAuthorised(JSONObject containerParams, HttpServletRequest request, HttpServletResponse response) {
      boolean isLoadContainersAuthorised = true;
      Long tabId = containerParams.getLong("tabId");
      String layoutID = containerParams.optString("LAYOUT_ID");
      long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutID));
      boolean isTabIdMatches = loginLayoutId == -1L && !LayoutUtil.isLayoutIdFromComplianceRequest(layoutID)
         ? false
         : TabsHandler.isTabInLayout(tabId, Long.parseLong(layoutID));
      if (!isTabIdMatches) {
         isLoadContainersAuthorised = false;
         LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
         CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
      }

      return isLoadContainersAuthorised;
   }

   @Override
   public boolean isLoadHeaderContainersAuthorised(JSONObject containerParams, HttpServletRequest request, HttpServletResponse response) {
      boolean isLoadHeaderContainersAuthorised = true;
      Long tabId = containerParams.getLong("tabId");
      String layoutID = containerParams.optString("LAYOUT_ID");
      long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutID));
      boolean isTabIdMatches = loginLayoutId == -1L && !LayoutUtil.isLayoutIdFromComplianceRequest(layoutID)
         ? false
         : TabsHandler.isTabInLayout(tabId, Long.parseLong(layoutID));
      if (!isTabIdMatches) {
         isLoadHeaderContainersAuthorised = false;
         LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
         CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
      }

      return isLoadHeaderContainersAuthorised;
   }

   @Override
   public boolean isLoadComponentAuthorised(JSONObject componentParams, HttpServletRequest request, HttpServletResponse response) {
      boolean isLoadComponentAuthorised = true;
      String layoutId = componentParams.optString("LAYOUT_ID");
      long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
      boolean isContainerIdMatches = loginLayoutId == -1L && !LayoutUtil.isLayoutIdFromComplianceRequest(layoutId)
         ? false
         : LayoutUtil.isContainerIdMatches(Long.parseLong(layoutId), Long.parseLong(componentParams.get("containerId").toString()));
      if (!isContainerIdMatches) {
         isLoadComponentAuthorised = false;
         LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
         CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
      }

      return isLoadComponentAuthorised;
   }

   @Override
   public boolean isMenuAvailable(String menuName) throws Exception {
      return false;
   }

   @Override
   public boolean isDefaultMenu(String menuName) {
      return true;
   }

   @Override
   public JSONArray getCustomWidgetModule() {
      return null;
   }

   @Override
   public JSONObject getContainerOptions(Long containerId) {
      return null;
   }

   @Override
   public void filterComponents(JSONArray componentList, Boolean isWebTab, String moduleName) {
   }

   @Override
   public boolean validateWebTabs(JSONArray webTabParams) {
      return false;
   }

   @Override
   public boolean isExtensionTab(Long layoutId) {
      return false;
   }
}
