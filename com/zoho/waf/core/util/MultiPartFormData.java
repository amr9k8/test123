package com.zoho.waf.core.util;

import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.constant.CommonConstant;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MultiPartFormData {
   private static final String CRLF = "\r\n";
   private String boundary = Long.toHexString(System.currentTimeMillis());
   private Map<String, List<FormDataDefinition>> formDataMap;

   public MultiPartFormData() {
      this.formDataMap = new LinkedHashMap<>();
   }

   public MultiPartFormData(Map<String, List<FormDataDefinition>> formDataMap) {
      this.formDataMap = formDataMap;
   }

   public MultiPartFormData(Collection<FormDataDefinition> parts) {
      this(convertToMap(parts));
   }

   public String getBoundary() {
      return this.boundary;
   }

   public Map<String, List<FormDataDefinition>> getFormDataMap() {
      return this.formDataMap;
   }

   public void addFormData(String fieldName, List<FormDataDefinition> formData) {
      if (this.formDataMap.containsKey(fieldName)) {
         formData.addAll(this.formDataMap.get(fieldName));
      }

      this.formDataMap.put(fieldName, formData);
   }

   public void write(OutputStream outputstream) throws IOException {
      DataOutputStream outputStream = null;

      try {
         outputStream = new DataOutputStream(outputstream);

         for (List<FormDataDefinition> partList : this.formDataMap.values()) {
            for (FormDataDefinition part : partList) {
               if (part.getFileName() == null) {
                  byte[] content = null;
                  InputStream inputStream = part.getInputStream();
                  if (inputStream != null) {
                     content = WAFCommonUtil.toByteArray(inputStream);
                  }

                  this.addFormData(part.getFieldName(), content, outputStream);
               } else {
                  this.addFileFormData(part, outputStream);
               }
            }
         }

         outputStream.writeBytes("--" + this.boundary + "--" + "\r\n");
         outputStream.flush();
      } finally {
         if (outputStream != null) {
            outputStream.close();
         }
      }
   }

   private void addFileFormData(FormDataDefinition part, DataOutputStream outputStream) throws IOException {
      InputStream inputStream = null;

      try {
         outputStream.writeBytes("--" + this.boundary + "\r\n");
         outputStream.writeBytes("Content-Disposition: form-data; name=\"" + part.getFieldName() + "\"");
         outputStream.writeBytes("; filename=\"");
         outputStream.write(part.getFileName().getBytes(CommonConstant.STD_CHARSET));
         outputStream.writeBytes("\"\r\n");
         if (part.getContentType() != null) {
            outputStream.writeBytes("Content-Type: " + part.getContentType() + "\r\n");
         }

         outputStream.writeBytes("\r\n");
         outputStream.flush();
         inputStream = part.getInputStream();
         if (inputStream != null) {
            byte[] buffer = new byte[4096];
            int bytesRead = -1;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
               outputStream.write(buffer, 0, bytesRead);
            }
         }

         outputStream.writeBytes("\r\n");
         outputStream.flush();
      } finally {
         if (inputStream != null) {
            inputStream.close();
         }
      }
   }

   private void addFormData(String name, byte[] value, DataOutputStream outputStream) throws IOException {
      outputStream.writeBytes("--" + this.boundary + "\r\n");
      outputStream.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"" + "\r\n");
      outputStream.writeBytes("Content-Type: text/plain; charset=" + CommonConstant.STD_CHARSET + "\r\n");
      outputStream.writeBytes("\r\n");
      if (value != null) {
         outputStream.write(value);
      }

      outputStream.writeBytes("\r\n");
      outputStream.flush();
   }

   private static Map<String, List<FormDataDefinition>> convertToMap(Collection<FormDataDefinition> partList) {
      if (partList != null) {
         Map<String, List<FormDataDefinition>> parts = new LinkedHashMap<>();

         for (FormDataDefinition part : partList) {
            if (part.getFieldName() != null) {
               parts.computeIfAbsent(part.getFieldName(), k -> {
                  return new ArrayList<>();
               }).add(part);
            }
         }

         return parts;
      } else {
         return null;
      }
   }
}
