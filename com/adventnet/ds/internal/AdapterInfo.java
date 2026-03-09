package com.adventnet.ds.internal;

import java.util.Properties;

public class AdapterInfo {
   private String name = null;
   private String classname = null;
   private Properties props = null;

   public void setName(String name) {
      this.name = name;
   }

   public String getName() {
      return this.name;
   }

   public void setClassName(String classname) {
      this.classname = classname;
   }

   public String getClassName() {
      return this.classname;
   }

   public void setProperties(Properties props) {
      this.props = props;
   }

   public Properties getProperties() {
      return this.props;
   }
}
