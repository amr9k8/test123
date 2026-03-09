package com.adventnet.customview;

import com.adventnet.model.Model;
import com.adventnet.persistence.DataObject;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class ViewData implements Serializable {
   protected DataObject customViewConfiguration;
   protected Model model;
   Map hashMap = new HashMap();

   protected ViewData() {
   }

   public ViewData(DataObject customViewConfiguration, Model model) {
      this.customViewConfiguration = customViewConfiguration;
      this.model = model;
   }

   public DataObject getCustomViewConfiguration() {
      return this.customViewConfiguration;
   }

   public void setCustomViewConfiguration(DataObject v) {
      this.customViewConfiguration = v;
   }

   public Model getModel() {
      return this.model;
   }

   public void setModel(Model v) {
      this.model = v;
   }

   public Object put(Object key, Object value) {
      return this.hashMap.put(key, value);
   }

   public Object remove(Object key) {
      return this.hashMap.remove(key);
   }

   public Object get(Object key) {
      return this.hashMap.get(key);
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff.append("<VIEWDATA>\n");
      buff.append(this.customViewConfiguration);
      buff.append("\n");
      buff.append(this.model);
      buff.append("\n");
      buff.append(this.hashMap);
      buff.append("\n</VIEWDATA>");
      return buff.toString();
   }
}
