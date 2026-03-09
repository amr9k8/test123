package com.adventnet.persistence.migration;

import com.adventnet.persistence.ConfigurationParser;
import java.io.File;
import java.util.HashMap;
import java.util.List;

public class PersistenceConfigChanges {
   private ConfigurationParser cp;
   private HashMap confNameVsValue;
   private HashMap confNameVsProps;
   private HashMap confNameVsList;
   private List configToBeReplaced;
   private File extendedConfigXml;

   public ConfigurationParser getCPObject() {
      return this.cp;
   }

   public void setCPObject(ConfigurationParser cp) {
      this.cp = cp;
   }

   public HashMap getConfNameVsValue() {
      return this.confNameVsValue;
   }

   public void setConfNameVsValue(HashMap confNameVsValue) {
      this.confNameVsValue = confNameVsValue;
   }

   public HashMap getConfNameVsProps() {
      return this.confNameVsProps;
   }

   public void setConfNameVsProps(HashMap confNameVsProps) {
      this.confNameVsProps = confNameVsProps;
   }

   public HashMap getConfNameVsList() {
      return this.confNameVsList;
   }

   public void setConfNameVsList(HashMap confNameVsList) {
      this.confNameVsList = confNameVsList;
   }

   public List getConfigToBeReplaced() {
      return this.configToBeReplaced;
   }

   public void setConfigToBeReplaced(List configToBeReplaced) {
      this.configToBeReplaced = configToBeReplaced;
   }

   public File getExtendedConfigXml() {
      return this.extendedConfigXml;
   }

   public void setExtendedConfigXml(File extendedConfigXml) {
      this.extendedConfigXml = extendedConfigXml;
   }
}
