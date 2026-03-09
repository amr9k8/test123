package com.manageengine.ads.fw.common.taglib;

import java.io.InputStream;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.jsp.tagext.TagSupport;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONObject;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class LayoutTag extends TagSupport {
   protected Long userId = null;
   private static final Logger LOGGER = Logger.getLogger(LayoutTag.class.getName());
   private static Long lastGeneratedUniqueId = 0L;
   protected JSONObject params = null;
   protected String layoutName = null;
   private String layoutType = "normal";
   protected HashMap attributesValue = new HashMap();
   private Long layoutId = 0L;
   protected Long layoutTagId = 1L;
   protected static HashMap<Long, HashMap> attributeMap = new HashMap<>();
   private static HashMap<String, Long> attributeIdMap = new HashMap<>();

   public LayoutTag() {
   }

   protected LayoutTag(HashMap attributesValue) {
      this.attributesValue = attributesValue;
   }

   public void setLayoutName(String layoutName) {
      this.layoutName = layoutName;
   }

   public Long getLayoutId() {
      return this.layoutId;
   }

   public void setLayoutId(Long layoutId) {
      this.layoutId = layoutId;
      this.attributesValue.put("layoutId", layoutId);
   }

   public void setLayoutType(String layoutType) {
      this.layoutType = layoutType;
      this.attributesValue.put("layoutType", layoutType);
      this.loadConfiguration(true);
   }

   public void setUserId(Long userId) {
      this.loadConfiguration();
      this.userId = userId;
   }

   public void setParams(JSONObject params) {
      this.params = params;
   }

   public void setCustomizationOptions(String options) {
      this.attributesValue.put("customizationOptions", options);
   }

   public void setResourceBundleBaseName(String baseName) {
      this.attributesValue.put("resourceBundleBaseName", baseName);
   }

   public void setDisableRHS(String flag) {
      this.attributesValue.put("disableRHS", flag);
   }

   public void setDisableLayoutHeader(String flag) {
      this.attributesValue.put("disableLayoutHeader", flag);
   }

   public void setHideContainerOptions(String flag) {
      this.attributesValue.put("hideContainerOptions", flag);
   }

   public void setIsCustomizable(String flag) {
      this.attributesValue.put("isCustomizable", flag);
   }

   public void setLhsSrc(String src) {
      this.attributesValue.put("lhsSrc", src);
   }

   public void setRhsSrc(String src) {
      this.attributesValue.put("rhsSrc", src);
   }

   public void setTabsSrc(String src) {
      this.attributesValue.put("tabsSrc", src);
   }

   public void setTabsRHSSrc(String src) {
      this.attributesValue.put("tabsRHSSrc", src);
   }

   public void setLhsContainersSrc(String src) {
      this.attributesValue.put("lhsContainersSrc", src);
   }

   public void setContainerSrc(String src) {
      this.attributesValue.put("containerSrc", src);
   }

   public void setContainerMenusSrc(String src) {
      this.attributesValue.put("containerMenusSrc", src);
   }

   public void setContainerOptionsSrc(String src) {
      this.attributesValue.put("containerOptionsSrc", src);
   }

   public void setContainerComponentsSrc(String src) {
      this.attributesValue.put("containerComponentsSrc", src);
   }

   public void setLhsHeaderSrc(String src) {
      this.attributesValue.put("lhsHeaderSrc", src);
   }

   public void setCustomWidgetOptionsSrc(String src) {
      this.attributesValue.put("customWidgetOptionsSrc", src);
   }

   public void setLhsFooterSrc(String src) {
      this.attributesValue.put("lhsFooterSrc", src);
   }

   public void setRhsHeaderSrc(String src) {
      this.attributesValue.put("rhsHeaderSrc", src);
   }

   public void setRhsFooterSrc(String src) {
      this.attributesValue.put("rhsFooterSrc", src);
   }

   public boolean isRHSDisabled() {
      return Boolean.parseBoolean(this.getAttribute("disableRHS"));
   }

   public boolean isLayoutHeaderDisabled() {
      return Boolean.parseBoolean(this.getAttribute("disableLayoutHeader"));
   }

   public boolean isLayoutCustomizable() {
      return Boolean.parseBoolean(this.getAttribute("isCustomizable"));
   }

   public boolean isContainerOptionsHidden() {
      return Boolean.parseBoolean(this.getAttribute("hideContainerOptions"));
   }

   public Long getUserId() {
      return this.userId;
   }

   public JSONObject getParams() {
      return this.params;
   }

   public String getResourceBundleBaseName() {
      return this.getAttribute("resourceBundleBaseName");
   }

   public String getLhsSrc() {
      return this.getAttribute("lhsSrc");
   }

   public String getRhsSrc() {
      return this.getAttribute("rhsSrc");
   }

   public String getTabsSrc() {
      return this.getAttribute("tabsSrc");
   }

   public String getTabsRHSSrc() {
      return this.getAttribute("tabsRHSSrc");
   }

   public String getLayoutType() {
      return this.getAttribute("layoutType");
   }

   public String getLhsContainersSrc() {
      return this.getAttribute("lhsContainersSrc");
   }

   public String getContainerSrc() {
      return this.getAttribute("containerSrc");
   }

   public String getContainerMenusSrc() {
      return this.getAttribute("containerMenusSrc");
   }

   public String getContainerOptionsSrc() {
      return this.getAttribute("containerOptionsSrc");
   }

   public String getContainerComponentsSrc() {
      return this.getAttribute("containerComponentsSrc");
   }

   public String getLhsHeaderSrc() {
      return this.getAttribute("lhsHeaderSrc");
   }

   public String getLhsFooterSrc() {
      return this.getAttribute("lhsFooterSrc");
   }

   public String getRhsHeaderSrc() {
      return this.getAttribute("rhsHeaderSrc");
   }

   public String getRhsFooterSrc() {
      return this.getAttribute("rhsFooterSrc");
   }

   public String getCustomizationOptions() {
      return this.getAttribute("customizationOptions");
   }

   public String getCustomWidgetOptionsSrc() {
      return this.getAttribute("customWidgetOptionsSrc");
   }

   private String getAttribute(String attribute) {
      this.loadConfiguration();
      return (String)this.attributesValue.get(attribute);
   }

   public void loadConfiguration(boolean... flags) {
      try {
         if (this.attributesValue.isEmpty() || flags.length >= 1 && flags[0]) {
            InputStream is = this.getClass().getClassLoader().getResourceAsStream("com/manageengine/ads/fw/common/taglib/layout.tld");
            DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
            Element ele = docFactory.newDocumentBuilder().parse(is).getDocumentElement();
            NodeList layoutList = ele.getElementsByTagName("tag");
            Element attribs = null;

            for (int i = 0; i < layoutList.getLength(); i++) {
               Element layoutElements = (Element)layoutList.item(i);
               if (layoutElements.getAttribute("type").equals(this.layoutType)) {
                  attribs = layoutElements;
               }
            }

            NodeList attributes = attribs.getElementsByTagName("attribute");

            for (int ix = 0; ix < attributes.getLength(); ix++) {
               Node attribute = attributes.item(ix);
               NodeList nameNode = ((Element)attribute).getElementsByTagName("name");
               NodeList defValNode = ((Element)attribute).getElementsByTagName("default-value");
               String name = nameNode.getLength() > 0 ? nameNode.item(0).getFirstChild().getNodeValue() : null;
               String defaultVal = defValNode.getLength() > 0 ? defValNode.item(0).getFirstChild().getNodeValue() : null;
               if (name != null) {
                  this.attributesValue.put(name, defaultVal);
               }
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception Occurred While Loading Layout Configuration: ", (Throwable)var14);
      }
   }

   public int doEndTag() {
      return 6;
   }

   public static LayoutTag getLayoutTag(Long layoutUniqueId) {
      return new LayoutTag(attributeMap.get(layoutUniqueId));
   }

   public synchronized Long getUniqueLayoutTagId() {
      String key = this.toString();
      if (attributeIdMap.containsKey(key)) {
         return attributeIdMap.get(key);
      } else {
         Long var2 = lastGeneratedUniqueId;
         lastGeneratedUniqueId = lastGeneratedUniqueId + 1L;
         attributeIdMap.put(key, lastGeneratedUniqueId);
         attributeMap.put(lastGeneratedUniqueId, this.attributesValue);
         return lastGeneratedUniqueId;
      }
   }

   public String toString() {
      return "LayoutTag [attributesValue=" + this.attributesValue + "]";
   }

   public Long getLayoutTagId() {
      return this.layoutTagId;
   }

   public void setLayoutTagId(Long layoutTagId) {
      this.layoutTagId = layoutTagId;
   }
}
