package com.manageengine.ads.fw.common.layout;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public interface LayoutAdapter {
   void preProcessLayout(JSONObject var1);

   void postProcessLayout(JSONObject var1);

   void preProcessContainers(JSONObject var1);

   void postProcessContainers(JSONObject var1);

   void preProcessComponent(JSONObject var1);

   void postProcessComponent(JSONObject var1);

   boolean isTabVsTemplateMappingNeeded();

   boolean isLoadLayoutAuthorised(JSONObject var1, HttpServletRequest var2, HttpServletResponse var3);

   boolean isLoadContainersAuthorised(JSONObject var1, HttpServletRequest var2, HttpServletResponse var3);

   boolean isLoadHeaderContainersAuthorised(JSONObject var1, HttpServletRequest var2, HttpServletResponse var3);

   boolean isLoadComponentAuthorised(JSONObject var1, HttpServletRequest var2, HttpServletResponse var3);

   JSONArray getCustomWidgetModule();

   default void processComponentData(JSONObject componentData) {
   }

   boolean isMenuAvailable(String var1) throws Exception;

   boolean isDefaultMenu(String var1);

   JSONObject getContainerOptions(Long var1);

   void filterComponents(JSONArray var1, Boolean var2, String var3);

   boolean validateWebTabs(JSONArray var1);

   boolean isExtensionTab(Long var1);
}
