package com.adventnet.iam.security;

import java.util.List;
import org.w3c.dom.Element;

public class ResponseLogRule {
   private long size = -1L;
   private List<String> allowedContentTypes = null;

   public ResponseLogRule(Element element) {
      String sizeAsString = element.getAttribute("size");
      if (SecurityUtil.isValid(sizeAsString)) {
         this.size = Long.parseLong(sizeAsString);
      }

      this.allowedContentTypes = SecurityUtil.getStringAsList(element.getAttribute("content-types"), ",");
   }

   public long getAllowedSize() {
      return this.size;
   }

   public List<String> getAllowedContentTypes() {
      return this.allowedContentTypes;
   }
}
