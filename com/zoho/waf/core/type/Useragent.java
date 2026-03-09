package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UseragentDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class Useragent implements UseragentDefinition {
   private Map<Component, ParsedObject> parsedComponents;
   private String deviceName;
   private String deviceType;
   private String osName;
   private int osMajorVersion;
   private int osMinorVersion;
   private String browserName;
   private int browserMajorVersion;
   private int browserMinorVersion;

   public Useragent(
      String device, String deviceType, String os, int osMajorVersion, int osMinorVersion, String browser, int browserMajorVersion, int browserMinorVersion
   ) {
      if (device != null && !StringUtil.isBlank(device)) {
         this.deviceName = StringUtil.toLowerCase(device);
      }

      if (deviceType != null && !StringUtil.isBlank(deviceType)) {
         this.deviceType = StringUtil.toLowerCase(deviceType);
      }

      if (os != null && !StringUtil.isBlank(os)) {
         this.osName = StringUtil.toLowerCase(os);
      }

      this.osMajorVersion = osMajorVersion;
      this.osMinorVersion = osMinorVersion;
      if (browser != null && !StringUtil.isBlank(browser)) {
         this.browserName = StringUtil.toLowerCase(browser);
      }

      this.browserMajorVersion = browserMajorVersion;
      this.browserMinorVersion = browserMinorVersion;
   }

   @Override
   public Object getValue() {
      return this;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof UseragentDefinition.USERAGENT_COMPONENT) {
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         this.parsedComponents.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof UseragentDefinition.USERAGENT_COMPONENT) {
         UseragentDefinition.USERAGENT_COMPONENT useragentComponent = (UseragentDefinition.USERAGENT_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents == null ? null : this.parsedComponents.get(useragentComponent);
         if (parsedObject == null) {
            Object object = null;
            switch (useragentComponent) {
               case DEVICE_NAME:
                  object = this.deviceName;
                  break;
               case DEVICE_TYPE:
                  object = this.deviceType;
                  break;
               case OS_NAME:
                  object = this.osName;
                  break;
               case OS_MAJOR_VERSION:
                  object = this.osMajorVersion;
                  break;
               case OS_MINOR_VERSION:
                  object = this.osMinorVersion;
                  break;
               case BROWSER_NAME:
                  object = this.browserName;
                  break;
               case BROWSER_MAJOR_VERSION:
                  object = this.browserMajorVersion;
                  break;
               case BROWSER_MINOR_VERSION:
                  object = this.browserMinorVersion;
            }

            parsedObject = new ParsedObject(object);
            this.setParsedComponentValue(useragentComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      if (component instanceof UseragentDefinition.USERAGENT_COMPONENT) {
         UseragentDefinition.USERAGENT_COMPONENT useragentComponent = (UseragentDefinition.USERAGENT_COMPONENT)component;
         switch (useragentComponent) {
            case DEVICE_NAME:
               return this.getDeviceName();
            case DEVICE_TYPE:
               return this.getDeviceType();
            case OS_NAME:
               return this.getOsName();
            case OS_MAJOR_VERSION:
               return this.getOsMajorVersion();
            case OS_MINOR_VERSION:
               return this.getOsMinorVersion();
            case BROWSER_NAME:
               return this.getBrowserName();
            case BROWSER_MAJOR_VERSION:
               return this.getBrowserMajorVersion();
            case BROWSER_MINOR_VERSION:
               return this.getBrowserMinorVersion();
         }
      }

      return null;
   }

   @Override
   public String getDeviceName() {
      return this.deviceName;
   }

   @Override
   public String getDeviceType() {
      return this.deviceType;
   }

   @Override
   public String getOsName() {
      return this.osName;
   }

   @Override
   public int getOsMajorVersion() {
      return this.osMajorVersion;
   }

   @Override
   public int getOsMinorVersion() {
      return this.osMinorVersion;
   }

   @Override
   public String getBrowserName() {
      return this.browserName;
   }

   @Override
   public int getBrowserMajorVersion() {
      return this.browserMajorVersion;
   }

   @Override
   public int getBrowserMinorVersion() {
      return this.browserMinorVersion;
   }

   @Override
   public String toString() {
      StringBuilder useragentStrBuilder = new StringBuilder();
      if (this.deviceName != null) {
         useragentStrBuilder.append(this.deviceName + ":");
      } else {
         useragentStrBuilder.append(":");
      }

      if (this.deviceType != null) {
         useragentStrBuilder.append(this.deviceType + ":");
      } else {
         useragentStrBuilder.append(":");
      }

      if (this.osName != null) {
         useragentStrBuilder.append(this.osName + ":");
      } else {
         useragentStrBuilder.append(":");
      }

      useragentStrBuilder.append(this.osMajorVersion + ":");
      useragentStrBuilder.append(this.osMinorVersion + ":");
      if (this.browserName != null) {
         useragentStrBuilder.append(this.browserName + ":");
      } else {
         useragentStrBuilder.append(":");
      }

      useragentStrBuilder.append(this.browserMajorVersion + ":");
      useragentStrBuilder.append(this.browserMinorVersion);
      return useragentStrBuilder.toString();
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(
         this.deviceName,
         this.deviceType,
         this.osName,
         this.osMajorVersion,
         this.osMinorVersion,
         this.browserName,
         this.browserMajorVersion,
         this.browserMinorVersion
      );
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         Useragent reference = (Useragent)obj;
         return this.browserMajorVersion == reference.browserMajorVersion
            && this.browserMinorVersion == reference.browserMinorVersion
            && Objects.equals(this.browserName, reference.browserName)
            && Objects.equals(this.deviceName, reference.deviceName)
            && Objects.equals(this.deviceType, reference.deviceType)
            && this.osMajorVersion == reference.osMajorVersion
            && this.osMinorVersion == reference.osMinorVersion
            && Objects.equals(this.osName, reference.osName);
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance(TypeDefinition.TYPE.USERAGENT.getName());
      dataFormat.put("TYPE", TypeDefinition.TYPE.USERAGENT.getName());
      dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_NAME.getName(), this.getDeviceName());
      dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_TYPE.getName(), this.getDeviceType());
      dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.OS_NAME.getName(), this.getOsName());
      if (this.getOsMajorVersion() != 0) {
         dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.OS_MAJOR_VERSION.getName(), this.getOsMajorVersion());
      }

      if (this.getOsMinorVersion() != 0) {
         dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.OS_MINOR_VERSION.getName(), this.getOsMinorVersion());
      }

      dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_NAME.getName(), this.getBrowserName());
      if (this.getBrowserMajorVersion() != 0) {
         dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MAJOR_VERSION.getName(), this.getBrowserMajorVersion());
      }

      if (this.getBrowserMinorVersion() != 0) {
         dataFormat.put(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MINOR_VERSION.getName(), this.getBrowserMinorVersion());
      }

      return dataFormat;
   }
}
