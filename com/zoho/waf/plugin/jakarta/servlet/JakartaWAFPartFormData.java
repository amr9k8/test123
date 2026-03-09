package com.zoho.waf.plugin.jakarta.servlet;

import com.zoho.waf.core.type.FormData;
import jakarta.servlet.http.Part;
import java.io.IOException;

public class JakartaWAFPartFormData extends FormData {
   private Part part;

   public JakartaWAFPartFormData(Part part) throws IOException {
      this.part = part;
      this.fieldName = part.getName();
      this.fileName = part.getSubmittedFileName();
      this.contentType = part.getContentType();
      this.inputStream = part.getInputStream();
   }
}
