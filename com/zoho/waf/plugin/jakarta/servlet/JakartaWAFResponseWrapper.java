package com.zoho.waf.plugin.jakarta.servlet;

import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.lib.httpapiaccess.HttpAPIResponsePrintWriterWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JakartaWAFResponseWrapper extends HttpServletResponseWrapper implements HttpResponseDefinition {
   private boolean commit = false;
   private static final Logger LOGGER = Logger.getLogger(JakartaWAFResponseWrapper.class.getName());
   private Map<Component, ParsedObject> parsedObjects = new HashMap<>();
   private PrintWriter printWriter;
   private JakartaWAFRequestWrapper request;

   public JakartaWAFResponseWrapper(JakartaWAFRequestWrapper request, HttpServletResponse response) {
      super(response);
      this.request = request;
   }

   @Override
   public void setBody(Object body) {
   }

   @Override
   public Object getBody() throws IOException {
      return super.getOutputStream();
   }

   @Override
   public Map<String, String[]> getHeaders() {
      Map<String, String[]> headers = new HashMap<>();

      for (String headerName : super.getHeaderNames()) {
         headers.put(headerName, super.getHeaders(headerName).toArray(new String[0]));
      }

      return headers;
   }

   @Override
   public void setCommitted(boolean commit) {
      this.commit = commit;
   }

   @Override
   public boolean isCommitted() {
      return !this.commit ? super.isCommitted() : true;
   }

   @Override
   public Object getValue() {
      return super.getResponse();
   }

   @Override
   public long getContentLength() {
      return -1L;
   }

   @Override
   public PrintWriter getWriter() throws IOException {
      if (this.printWriter == null) {
         try {
            this.printWriter = new HttpAPIResponsePrintWriterWrapper(this.request, super.getWriter());
         } catch (AttackProtectionException var2) {
            throw new IOException(var2.getMessage());
         }
      }

      return this.printWriter;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT responseComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedObjects.get(responseComponent);
         if (parsedObject == null) {
            Object value = null;
            switch (responseComponent) {
               case STATUS:
                  value = this.getStatus();
                  break;
               case HEADER:
                  value = this.getHeaders();
                  break;
               case BODY:
                  try {
                     value = this.getBody();
                  } catch (IOException var6) {
                     LOGGER.log(Level.SEVERE, "Getting response body fail with exception: {0}", var6.getMessage());
                  }
            }

            parsedObject = new ParsedObject(value);
            this.parsedObjects.put(responseComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public OutputStream getOutputStream() throws IOException {
      return super.getOutputStream();
   }
}
