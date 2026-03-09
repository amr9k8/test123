package com.manageengine.ads.fw.common.servlet;

import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ServletForwardHandler implements ServletForwardInterface {
   private static final Logger LOGGER = Logger.getLogger(ServletForwardHandler.class.getName());
   private JSONObject servletForwards;

   private JSONObject getSetServletForwards() {
      if (this.servletForwards == null) {
         this.setServletForwards();
      }

      return this.servletForwards;
   }

   private void setServletForwards() {
      try {
         this.servletForwards = new JSONObject();
         String filePath = System.getProperty("server.home") + File.separator + CommonUtil.getProductParamValue("SERVLET_FORWARD_XML");
         File file = new File(filePath);
         DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
         DocumentBuilder db = dbf.newDocumentBuilder();
         Document doc = db.parse(file);
         doc.getDocumentElement().normalize();
         NodeList nodeList = doc.getElementsByTagName("request");

         for (int itr = 0; itr < nodeList.getLength(); itr++) {
            Node node = nodeList.item(itr);
            if (node.getNodeType() == 1) {
               Element eElement = (Element)node;
               String requestURL = eElement.getAttribute("url");
               NodeList forwards = eElement.getElementsByTagName("forward");
               JSONObject forwardList = new JSONObject();

               for (int i = 0; i < forwards.getLength(); i++) {
                  Node forwardNode = forwards.item(i);
                  Element forward = (Element)forwardNode;
                  if (forward.getAttribute("name") != null) {
                     forwardList.put(forward.getAttribute("name"), forward.getAttribute("path"));
                  }
               }

               this.servletForwards.put(requestURL, forwardList);
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Error in getting redirect urls : ", (Throwable)var16);
      }
   }

   @Override
   public String getforwardURL(String requestURL, String name) {
      String forwardUrl = null;

      try {
         if (this.getSetServletForwards().has(requestURL)) {
            forwardUrl = this.getSetServletForwards().getJSONObject(requestURL).optString(name, null);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting forwarded URL", (Throwable)var5);
      }

      return forwardUrl;
   }
}
