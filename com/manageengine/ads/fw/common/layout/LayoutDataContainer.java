package com.manageengine.ads.fw.common.layout;

import org.json.JSONObject;

public class LayoutDataContainer {
   public JSONObject layoutsBasedOnGroups = null;
   public JSONObject layouts = null;
   public JSONObject tabs = null;
   public JSONObject tabContainers = null;
   public JSONObject containers = null;
   public JSONObject containerMenus = null;
   public JSONObject containerOptions = null;
   public JSONObject containerComponent = null;
   public JSONObject containerNavigator = null;
   public JSONObject rhsContainers = null;
   public JSONObject headerContainers = null;
   public JSONObject component = null;

   public void setLayoutsBasedOnGroup(JSONObject dataModel) {
      this.layoutsBasedOnGroups = dataModel;
   }

   public void setLayout(JSONObject dataModel) {
      this.layouts = dataModel;
   }

   public void setTab(JSONObject dataModel) {
      this.tabs = dataModel;
   }

   public void setTabContainer(JSONObject dataModel) {
      this.tabContainers = dataModel;
   }

   public void setContainer(JSONObject dataModel) {
      this.containers = dataModel;
   }

   public void setContainerMenus(JSONObject dataModel) {
      this.containerMenus = dataModel;
   }

   public void setContainerOptions(JSONObject dataModel) {
      this.containerOptions = dataModel;
   }

   public void setContainerComponent(JSONObject dataModel) {
      this.containerComponent = dataModel;
   }

   public void setRHSContainers(JSONObject dataModel) {
      this.rhsContainers = dataModel;
   }

   public void setHeaderContainers(JSONObject headerContainers) {
      this.headerContainers = headerContainers;
   }

   public void setComponent(JSONObject component) {
      this.component = component;
   }
}
