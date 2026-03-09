package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;
import java.util.List;
import org.w3c.dom.Element;

public class MetadataRemovalPolicy {
   private String name = null;
   private List<String> exclude = null;
   private String type;

   public MetadataRemovalPolicy(Element element) {
      this.name = element.getAttribute("name");
      this.type = element.getAttribute("type");
      String excludedFields = element.getAttribute("exclude");
      if (SecurityUtil.isValid(excludedFields)) {
         if (!"exif".equals(this.type)) {
            throw new UnsupportedOperationException(
               "Exclude option is currently supported only for exif fields and is not yet supported for: '" + this.type + "'"
            );
         }

         this.exclude = SecurityUtil.getStringAsList(StringUtil.toLowerCase(excludedFields), ",");
      }
   }

   public String getName() {
      return this.name;
   }

   public List<String> getExcludedFields() {
      return this.exclude;
   }

   public String getType() {
      return this.type;
   }
}
