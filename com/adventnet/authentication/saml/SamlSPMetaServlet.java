package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.settings.Metadata;
import java.io.IOException;
import java.io.OutputStream;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SamlSPMetaServlet extends HttpServlet {
   private void processRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String metadata = null;

      try {
         Metadata metadataObj = new Metadata(request);
         metadata = metadataObj.getMetadataString();
      } catch (Exception var6) {
         throw new Exception(var6);
      }

      response.setHeader("Content-Disposition", "attachment; filename=metadata.xml");
      OutputStream os = response.getOutputStream();
      StringBuilder sb = new StringBuilder();
      sb.append(metadata);
      os.write(sb.toString().getBytes("UTF-8"));
      os.flush();
      os.close();
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception during SAML authentication" + var4);
      }
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception during SAML authentication" + var4);
      }
   }
}
