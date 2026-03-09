package com.manageengine.ads.fw.util;

import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import java.net.ConnectException;
import java.net.URL;
import java.net.URLConnection;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class FeedParserUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONArray getRSSAsJSON(String feedURL) {
      JSONArray feeds = new JSONArray();
      URLConnection urlConnection = null;

      try {
         DocumentBuilder dBuilder = SecurityUtil.getDocumentBuilder();
         Document doc = null;

         try {
            doc = dBuilder.parse(feedURL);
         } catch (ConnectException var10) {
            doc = dBuilder.parse(ADSURLConnection.openURLConnectionWithProxy(new URL(feedURL)).getInputStream());
         }

         doc.getDocumentElement().normalize();
         NodeList nList = doc.getElementsByTagName("item");

         for (int temp = 0; temp < nList.getLength(); temp++) {
            Node nNode = nList.item(temp);
            if (nNode.getNodeType() == 1) {
               JSONObject obj = new JSONObject();
               Element eElement = (Element)nNode;
               obj.put("title", eElement.getElementsByTagName("title").item(0).getTextContent());
               obj.put("link", eElement.getElementsByTagName("link").item(0).getTextContent());
               obj.put("publishedDate", eElement.getElementsByTagName("pubDate").item(0).getTextContent());
               obj.put("author", eElement.getElementsByTagName("dc:creator").item(0).getTextContent());
               feeds.put(obj);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception occured in parsing RSS Feeds " + var11.getMessage());
         var11.printStackTrace();
      }

      return feeds;
   }
}
