package com.zoho.waf.old.rule;

import com.zoho.waf.util.XMLUtil;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class Configuration {
   public static final String VALIDATION_MODE = "validation.mode";
   public static final String CAPTURE_ALL_ERRORS = "capture.all.errors";
   private String name;
   private Object value;
   private String action;

   public Configuration(String name, Element element) {
      this.name = name;
      this.value = XMLUtil.getAttribute(element, "value");
   }

   public Configuration(String name, Object value) {
      this.name = name;
      this.value = value;
   }

   public String getName() {
      return this.name;
   }

   public Object getValue() {
      return this.value;
   }

   public JSONObject toJSON() {
      JSONObject object = new JSONObject();
      if (this.getName().equalsIgnoreCase("validation.mode") && "learning".equalsIgnoreCase(this.getValue().toString())) {
         return null;
      } else {
         object.put("name", this.getName());
         object.put("value", this.getValue());
         return object;
      }
   }

   public static String getConfigurationValue(Element element, String configurationName) {
      String configurationValue = null;
      if (element != null) {
         configurationValue = element.getAttribute(getConfigurationName(configurationName));
      }

      return configurationValue;
   }

   public static String getConfigurationName(String configurationName) {
      return "_c_" + configurationName.replace('.', '_');
   }

   public Element toXML(Element item_ele, Document doc) {
      Element conf_item_ele = doc.createElement("configuration");
      item_ele.appendChild(conf_item_ele);
      conf_item_ele.setAttribute("name", this.getName());
      conf_item_ele.setAttribute("value", this.getValue().toString());
      return item_ele;
   }
}
