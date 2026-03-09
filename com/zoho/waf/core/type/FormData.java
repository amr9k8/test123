package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.core.type.util.TypeInstanceUtil;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.constant.CommonConstant;
import com.zoho.waf.util.format.DataFormat;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public class FormData implements FormDataDefinition {
   private static final String CONTENT_TYPE = "Content-Type";
   protected Map<Component, ParsedObject> parsedComponents;
   protected String fieldName;
   protected Map<String, String[]> headers;
   protected String fileName;
   protected String contentType;
   protected Object content;
   protected InputStream inputStream;

   public FormData() {
   }

   public FormData(String fieldName) {
      this.fieldName = fieldName;
   }

   public FormData(DataFormat dataFormat) throws IOException {
      this.fieldName = dataFormat.getString(FormDataDefinition.FORM_DATA_COMPONENT.FIELD_NAME.name());
      this.fileName = dataFormat.getString(FormDataDefinition.FORM_DATA_COMPONENT.FILE_NAME.name());
      this.content = dataFormat.get(FormDataDefinition.FORM_DATA_COMPONENT.CONTENT.name());
      if (this.content instanceof String) {
         this.inputStream = new ByteArrayInputStream(((String)this.content).getBytes());
      }

      this.headers = TypeInstanceUtil.newMap(dataFormat.getFirstChildAsFormat(FormDataDefinition.FORM_DATA_COMPONENT.HEADER.name()));
      this.contentType = getContentType(this.headers);
   }

   private static String getContentType(Map<String, String[]> headers) {
      return headers.containsKey("Content-Type") ? headers.get("Content-Type")[0] : null;
   }

   @Override
   public String getFieldName() {
      return this.fieldName;
   }

   public void setFileName(String fileName) {
      this.fileName = fileName;
   }

   @Override
   public String getFileName() {
      return this.fileName;
   }

   public void addHeader(String name, String[] value) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      this.headers.put(name, value);
   }

   public void addHeader(String name, String value) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      if (!this.headers.containsKey(name)) {
         this.headers.put(name, new String[0]);
      }

      String[] values = this.headers.get(name);
      values = Arrays.copyOf(values, values.length + 1);
      values[values.length - 1] = value;
      this.headers.put(name, values);
   }

   @Override
   public String getHeader(String name) {
      if (this.headers != null) {
         String[] values = this.headers.get(name);
         if (values != null) {
            return values[0];
         }
      }

      return null;
   }

   @Override
   public Collection<String> getHeaders(String name) {
      if (this.headers != null) {
         String[] values = this.headers.get(name);
         if (values != null) {
            return Arrays.asList(values);
         }
      }

      return null;
   }

   @Override
   public Collection<String> getHeaderNames() {
      return this.headers != null ? this.headers.keySet() : null;
   }

   public Map<String, String[]> getHeaders() {
      return this.headers;
   }

   @Override
   public Object getValue() {
      return null;
   }

   public void setContentType(String contentType) {
      this.contentType = contentType;
   }

   @Override
   public String getContentType() {
      return this.contentType;
   }

   public void setContent(Object content) {
      this.content = content;
   }

   @Override
   public Object getContent() {
      return this.content;
   }

   @Override
   public InputStream getInputStream() throws IOException {
      if (this.inputStream == null) {
         if (this.content instanceof String) {
            this.inputStream = new ByteArrayInputStream(((String)this.content).getBytes(CommonConstant.STD_CHARSET));
         } else if (this.content instanceof byte[]) {
            this.inputStream = new ByteArrayInputStream((byte[])this.content);
         } else if (this.content instanceof InputStream) {
            this.inputStream = (InputStream)this.content;
         }
      }

      return this.inputStream;
   }

   public void setInputStream(InputStream inputStream) {
      this.inputStream = inputStream;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (this.parsedComponents == null) {
         this.parsedComponents = new HashMap<>();
      }

      this.parsedComponents.put(component, componentValue);
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof FormDataDefinition.FORM_DATA_COMPONENT) {
         FormDataDefinition.FORM_DATA_COMPONENT partComponent = (FormDataDefinition.FORM_DATA_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents != null ? this.parsedComponents.get(partComponent) : null;
         if (parsedObject == null) {
            Object obj = null;
            switch (partComponent) {
               case FIELD_NAME:
                  obj = this.getFieldName();
                  break;
               case HEADER:
                  obj = this.getHeaders();
                  break;
               case FILE_NAME:
                  obj = this.getFileName();
                  break;
               case CONTENT:
                  obj = this.getContent();
            }

            parsedObject = new ParsedObject(obj);
            this.parsedComponents.put(partComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public void setValidatedComponentValue(Component component, Object value) {
      if (component instanceof FormDataDefinition.FORM_DATA_COMPONENT) {
         FormDataDefinition.FORM_DATA_COMPONENT partComponent = (FormDataDefinition.FORM_DATA_COMPONENT)component;
         switch (partComponent) {
            case FIELD_NAME:
               this.fieldName = (String)value;
               break;
            case HEADER:
               this.headers = (Map<String, String[]>)value;
               break;
            case FILE_NAME:
               this.fileName = (String)value;
               break;
            case CONTENT:
               this.content = value;
               this.inputStream = null;
         }
      }
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      if (component instanceof FormDataDefinition.FORM_DATA_COMPONENT) {
         FormDataDefinition.FORM_DATA_COMPONENT partComponent = (FormDataDefinition.FORM_DATA_COMPONENT)component;
         switch (partComponent) {
            case FIELD_NAME:
               return this.getFieldName();
            case HEADER:
               return this.getHeaders();
            case FILE_NAME:
               return this.getFileName();
            case CONTENT:
               return this.getContent();
         }
      }

      return null;
   }
}
