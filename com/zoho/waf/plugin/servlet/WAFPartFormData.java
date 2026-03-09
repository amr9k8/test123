package com.zoho.waf.plugin.servlet;

import com.zoho.waf.core.type.FormData;
import java.io.IOException;
import javax.servlet.http.Part;

public class WAFPartFormData extends FormData {
   private Part part;

   public WAFPartFormData(Part part) throws IOException {
      this.part = part;
      this.fieldName = part.getName();
      this.fileName = part.getSubmittedFileName();
      this.contentType = part.getContentType();
      this.inputStream = part.getInputStream();
   }
}
