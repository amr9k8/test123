package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.adventnet.sym.adsm.common.server.servlet.HtmlHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.StringTokenizer;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.apache.struts.upload.MultipartRequestWrapper;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;
import org.json.JSONStringer;
import org.json.JSONWriter;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class ClientUtil {
   public static Hashtable getUserGroupList(String[] ar) {
      Hashtable hash = new Hashtable();

      try {
         ArrayList userList = new ArrayList();
         ArrayList groupList = new ArrayList();
         Criteria crit = null;

         for (int i = 0; ar != null && i < ar.length; i++) {
            if (crit == null) {
               crit = new Criteria(new Column("ADSMMailBoxObjects", "DISTINGUISHED_NAME"), ar[i], 0);
            } else {
               crit = crit.or(new Criteria(new Column("ADSMMailBoxObjects", "DISTINGUISHED_NAME"), ar[i], 0));
            }
         }

         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMMailBoxObjects", crit);
         Iterator it = obj.getRows("ADSMMailBoxObjects");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String objClass = (String)r.get("OBJECT_CLASS");
            if (objClass.equalsIgnoreCase("group")) {
               groupList.add(r.get("DISTINGUISHED_NAME"));
            } else {
               userList.add(r.get("DISTINGUISHED_NAME"));
            }
         }

         hash.put("users", userList);
         hash.put("groups", groupList);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return hash;
   }

   public static ArrayList getList(String[] ar) {
      ArrayList l = new ArrayList();

      for (int i = 0; ar != null && i < ar.length; i++) {
         l.add(ar[i]);
      }

      return l;
   }

   public static String getString(String[] ar) {
      StringBuffer str = new StringBuffer();

      for (int i = 0; ar != null && i < ar.length; i++) {
         if (str.length() > 0) {
            str.append(",");
         }

         str.append(ar[i]);
      }

      return str.toString();
   }

   public static int indexOf(Long[] ar, Long val) {
      int index = -1;
      if (ar != null && val != null) {
         for (int i = 0; i < ar.length; i++) {
            if (ar[i].equals(val)) {
               index = i;
            }
         }

         return index;
      } else {
         return index;
      }
   }

   public static String getSplitString(String s, int size) {
      StringBuffer buf = new StringBuffer();
      int len = s.length();
      int l = 0;

      while (len > size) {
         String str = s.substring(l, l + size);
         int index = str.indexOf(" ");
         if (index == -1) {
            buf.append(str + " ");
            len -= size;
            l += size;
         } else {
            buf.append(str.substring(0, index + 1));
            len -= index + 1;
            l += index + 1;
         }
      }

      buf.append(s.substring(l));
      return buf.toString();
   }

   public static String getBaseURL(HttpServletRequest request) {
      String baseURL = "";

      try {
         String context = request.getContextPath().toString();
         if (!context.equals("")) {
            baseURL = context + "/";
         } else {
            baseURL = "/";
         }

         baseURL = baseURL + "help";
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return baseURL;
   }

   public static void setStatusXMLElement(HttpServletResponse response, String messageType, String message) {
      setStatusXMLElement(response, messageType, message, null);
   }

   public static void setStatusXMLElement(HttpServletResponse response, String messageType, String message, Hashtable props) {
      ByteArrayOutputStream outNode = null;

      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setValidating(true);
         DocumentBuilder builder = factory.newDocumentBuilder();
         Document document = builder.newDocument();
         Element data = document.createElement("data");
         document.appendChild(data);
         Element creationStatusElement = document.createElement("status");
         creationStatusElement.setAttribute("messageType", messageType);
         creationStatusElement.setAttribute("message", message);
         if (props != null) {
            Enumeration e = props.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String val = props.get(key).toString();
               creationStatusElement.setAttribute(key, val);
            }
         }

         data.appendChild(creationStatusElement);
         response.setContentType("text/xml");
         DOMSource source = new DOMSource(data);
         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         transformer.setOutputProperty("encoding", System.getProperty("file.encoding"));
         outNode = new ByteArrayOutputStream();
         StreamResult result = new StreamResult(outNode);
         transformer.transform(source, result);
         PrintWriter writer = response.getWriter();
         writer.print(outNode);
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static void setAPCXMLElement(HttpServletResponse response, String[] paramsName, ArrayList list) {
      ByteArrayOutputStream outNode = null;

      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setValidating(true);
         DocumentBuilder builder = factory.newDocumentBuilder();
         Document document = builder.newDocument();
         Element data = document.createElement("data");
         document.appendChild(data);
         Element creationStatusElement = document.createElement("status");

         for (int i = 0; i < list.size(); i++) {
            creationStatusElement.setAttribute(paramsName[i], list.get(i).toString());
         }

         data.appendChild(creationStatusElement);
         response.setContentType("text/xml");
         DOMSource source = new DOMSource(data);
         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         transformer.setOutputProperty("encoding", System.getProperty("file.encoding"));
         outNode = new ByteArrayOutputStream();
         StreamResult result = new StreamResult(outNode);
         transformer.transform(source, result);
         PrintWriter writer = response.getWriter();
         writer.print(outNode);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public static void setACLXMLElement(HttpServletResponse response, ArrayList acList) {
      ByteArrayOutputStream outNode = null;

      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setValidating(true);
         DocumentBuilder builder = factory.newDocumentBuilder();
         Document document = builder.newDocument();
         Element data = document.createElement("data");
         document.appendChild(data);
         Element count = document.createElement("count");
         count.setAttribute("value", String.valueOf(acList.size()));
         data.appendChild(count);

         for (Object object : acList) {
            Element aceElement = document.createElement("ACE");
            Properties properties = (Properties)object;
            Enumeration keys = properties.keys();

            while (keys.hasMoreElements()) {
               String key = (String)keys.nextElement();
               aceElement.setAttribute(key, properties.get(key).toString());
            }

            data.appendChild(aceElement);
         }

         response.setContentType("text/xml");
         DOMSource source = new DOMSource(data);
         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         transformer.setOutputProperty("encoding", System.getProperty("file.encoding"));
         outNode = new ByteArrayOutputStream();
         StreamResult result = new StreamResult(outNode);
         transformer.transform(source, result);
         PrintWriter writer = response.getWriter();
         writer.print(outNode);
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static void setFormatXMLElement(HttpServletResponse response, String formatValue) {
      ByteArrayOutputStream outNode = null;

      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setValidating(true);
         DocumentBuilder builder = factory.newDocumentBuilder();
         Document document = builder.newDocument();
         Element data = document.createElement("data");
         document.appendChild(data);
         Element format = document.createElement("format");
         format.setAttribute("formatValue", formatValue);
         data.appendChild(format);
         response.setContentType("text/xml");
         DOMSource source = new DOMSource(data);
         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         transformer.setOutputProperty("encoding", System.getProperty("file.encoding"));
         outNode = new ByteArrayOutputStream();
         StreamResult result = new StreamResult(outNode);
         transformer.transform(source, result);
         PrintWriter writer = response.getWriter();
         writer.print(outNode);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static boolean checkAuthorization(HttpServletRequest request, long id) {
      return checkAuthorization(request, new long[]{id});
   }

   public static boolean checkAuthorization(HttpServletRequest request, long[] id) {
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      Long[] ids = (Long[])aaaDetails.get("ACTION_TEXT");
      return checkAuthorization(ids, id);
   }

   public static boolean checkAuthorization(Long[] ids, long id) {
      return checkAuthorization(ids, new long[]{id});
   }

   public static boolean checkAuthorization(Long[] ids, long[] id) {
      for (int i = 0; i < id.length; i++) {
         for (int j = 0; j < ids.length; j++) {
            if (id[i] == -1L || ids[j] == id[i]) {
               return true;
            }
         }
      }

      return false;
   }

   public static boolean checkAuthorization(HttpServletRequest request, Long id) {
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      Long[] ids = (Long[])aaaDetails.get("ACTION_TEXT");

      for (int i = 0; i < ids.length; i++) {
         if (ids[i].equals(id)) {
            return true;
         }
      }

      return false;
   }

   public static boolean getModifyStatus(boolean checkStatus, HttpServletRequest request, long id, String type) {
      boolean b = false;
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      Long[] ids = (Long[])aaaDetails.get("ACTION_TEXT");
      if (checkStatus && !checkAuthorization(ids, id)) {
         b = true;
      }

      return b;
   }

   public static boolean getTextBoxStatusString(boolean checkStatus, HttpServletRequest request, long id) {
      boolean b = false;
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      Long[] ids = (Long[])aaaDetails.get("ACTION_TEXT");
      if (checkStatus && !checkAuthorization(ids, id)) {
         b = true;
      }

      return b;
   }

   public static String getCheckBoxStatusString(boolean checkStatus, HttpServletRequest request, long id) {
      return getTextBoxStatusString(checkStatus, request, id) ? "disabled" : "";
   }

   public static String getRoleCheckStatus(DataObject roleObj, String[] actions, Long actionId, String tableName) {
      String str = "";
      if (roleObj != null) {
         try {
            Row r = roleObj.getRow(tableName, new Criteria(new Column(tableName, "ACTION_ID"), actionId, 0));
            if (r != null) {
               str = "checked";
            }
         } catch (Exception var6) {
            var6.printStackTrace();
         }
      } else if (actions != null) {
         for (int i = 0; i < actions.length; i++) {
            if (actions[i].equals(actionId.toString())) {
               str = "checked";
            }
         }
      }

      return str;
   }

   public static String scriptEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\\", "\"", "'", "\n"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               if (s.equalsIgnoreCase("\\")) {
                  ret = ret.replaceAll("\\\\", "\\\\\\\\");
               } else {
                  ret = ret.replaceAll(s, "\\\\" + s);
               }
            }
         }

         return ret;
      }
   }

   public static String htmlEscape(String str) {
      return HtmlUtil.htmlEscape(str);
   }

   public static String keyToolEscape(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"\"", ",", ";"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               ret = ret.replaceAll(s, "\\\\" + s);
            }
         }

         return ret;
      }
   }

   public static String getOUName(String domainName, ArrayList ouList, String ouDNName) {
      String ouName = "";

      for (int k = 0; k < ouList.size(); k++) {
         Properties ouProp = (Properties)ouList.get(k);
         String ouDN = ouProp.getProperty("DISTINGUISHED_NAME");
         if (ouDNName.equalsIgnoreCase(ouDN)) {
            String ou = ReportAttributeHandler.getInstance().getLocation(domainName, ouDNName);
            ouName = ouProp.getProperty("OU_NAME") + " [" + ou + "]";
         }
      }

      return ouName;
   }

   public static StringBuffer getOUName(String ouDNName) {
      StringBuffer ouName = new StringBuffer();
      String name = StrUtil.getNameFromDN(ouDNName);
      String location = StrUtil.getCanonicalName(ouDNName, 1);
      if (name != null) {
         ouName.append(name);
         if (location != null) {
            ouName.append("[").append(location).append("]");
         }
      }

      return ouName;
   }

   public static String getColumnName(String displayName) {
      String str = "";

      try {
         String columnName = displayName.toUpperCase();
         char[] ar = columnName.toCharArray();

         for (int i = 0; i < ar.length; i++) {
            if (!Character.isLetter(ar[i]) && !Character.isDigit(ar[i])) {
               str = str + "_";
            } else {
               str = str + ar[i];
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return str;
   }

   public static String outWriter(HttpServletRequest request, String delimiter, String fileName) {
      String ret = null;

      try {
         String basepath = request.getSession().getServletContext().getRealPath("/");
         String filePath = basepath + "html" + File.separator + fileName;
         String fileContent = FileUtil.getFileContent(filePath, delimiter);
         ret = HtmlHandler.replaceResourceBundle(fileContent, ResourceBundleMgr.getInstance().getBundle(request));
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return ret;
   }

   public static String getLocalizedString(String value) {
      StringBuffer fmtString = new StringBuffer();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         StringTokenizer st = new StringTokenizer(value, " ");

         while (st.hasMoreTokens()) {
            fmtString.append(rb.getString(st.nextToken()));
            fmtString.append(" ");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return fmtString.toString();
   }

   public static String getInputElement(String type, String propertyName, String propertyValue, ArrayList attrList, DynaValidatorForm bean) {
      String element = "";

      try {
         if (type.equals("button")) {
            if (propertyName.equals("save")) {
               element = element + "<div class=\"flLeft common-bgcolor common-bordercolor EnableBtn\">";
               element = element
                  + "<input value=\""
                  + IAMEncoder.encodeHTMLAttribute(propertyValue)
                  + "\" name=\""
                  + IAMEncoder.encodeHTMLAttribute(propertyName)
                  + "\" id=\""
                  + IAMEncoder.encodeHTMLAttribute(propertyName)
                  + "\" class=\"normalBoldFont fntSize fntFamily\" type=\"button\" "
                  + IAMEncoder.encodeHTMLAttribute(attrList.get(0).toString())
                  + " />";
               element = element + "</div>";
               element = element + "<div class=\"flLeft\">&nbsp;</div>";
            } else if (propertyName.equals("cancel")) {
               element = element + "<div class=\"flLeft common-bgcolor DisableBtn\">";
               element = element
                  + "<input value=\""
                  + IAMEncoder.encodeHTMLAttribute(propertyValue)
                  + "\" name=\""
                  + IAMEncoder.encodeHTMLAttribute(propertyName)
                  + "\" id=\""
                  + IAMEncoder.encodeHTMLAttribute(propertyName)
                  + "\" class=\"normalBoldFont fntSize fntFamily\" type=\"button\" "
                  + IAMEncoder.encodeHTMLAttribute(attrList.get(0).toString())
                  + " />";
               element = element + "</div>";
            }
         } else {
            element = element
               + "<input type=\""
               + IAMEncoder.encodeHTMLAttribute(type)
               + "\" id=\""
               + IAMEncoder.encodeHTMLAttribute(propertyName)
               + "\" name=\""
               + IAMEncoder.encodeHTMLAttribute(propertyName)
               + "\" value=\""
               + IAMEncoder.encodeHTMLAttribute(propertyValue)
               + "\" ";

            for (int i = 0; i < attrList.size(); i++) {
               element = element + attrList.get(i) + " ";
            }

            if ("radio".equalsIgnoreCase(type)) {
               String selectedVal = (String)bean.get(propertyName);
               if (propertyValue.equalsIgnoreCase(selectedVal)) {
                  element = element + " checked=\"true\" ";
               }
            }

            element = element + ">";
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return element;
   }

   public static String getSelectElement(
      String selPropertyName, String optPropertyName, String optPropertyValue, DynaValidatorForm bean, AdventNetResourceBundle rb
   ) {
      StringBuffer element = new StringBuffer();

      try {
         Object selValue = bean.get(selPropertyName);
         if (selValue == null) {
            selValue = "";
         }

         Object[] optNames = (Object[])bean.get(optPropertyName);
         Object[] optValues = (Object[])bean.get(optPropertyValue);
         String schName = (String)bean.get("SCHEDULE_NAME");
         String onChange = "";
         if ("adssp.xml.schedule.name.adupdate".equalsIgnoreCase(schName) && selPropertyName.equals("TIME_PERIOD")) {
            onChange = " onchange=\"alterHourlyMinVals(this.id)\" ";
         }

         element.append("<select id=\"" + selPropertyName + "\" name=\"" + selPropertyName + "\" class=\"fntFamily fntSize\"" + onChange + " >");

         for (int j = 0; j < optNames.length; j++) {
            element.append("<option value=\"" + IAMEncoder.encodeHTMLAttribute(optValues[j].toString()) + "\" ");
            if (optValues[j].equals(selValue)) {
               element.append(" selected=\"true\"");
            }

            element.append("/>");
            element.append(IAMEncoder.encodeHTML(rb.getString(optNames[j].toString())));
            element.append("</option>");
         }

         element.append("</select>");
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return element.toString();
   }

   public static String getFolderPath(String folderName) {
      String folderHome = new File(System.getProperty("server.home")).getAbsolutePath();
      return folderHome.replaceFirst("\\\\bin\\\\..", "\\\\" + folderName + "");
   }

   public static String getJSONStringerFromHashTable(Hashtable ht) {
      JSONStringer json = new JSONStringer();
      JSONWriter str = null;
      String jsonStr = null;

      try {
         str = json.object();

         for (Object obj : ht.keySet()) {
            json.key((String)obj);
            json.value(ht.get(obj));
         }

         str = json.endObject();
         jsonStr = json.toString();
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return jsonStr;
   }

   public static void setJSONElement(HttpServletResponse response, JSONObject json) {
      try {
         response.setContentType("application/json");
         PrintWriter writer = response.getWriter();
         writer.print(json.toString());
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static File getFileFromRequest(HttpServletRequest request, String paramName) {
      File file = null;

      try {
         SecurityRequestWrapper secrequest = (SecurityRequestWrapper)((MultipartRequestWrapper)request).getRequest();
         UploadedFileItem item = secrequest.getMultipartParameter(paramName);
         if (item != null) {
            file = item.getUploadedFile();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return file;
   }

   public static String getUploadedFileName(HttpServletRequest request, String paramName) {
      String fileName = null;

      try {
         SecurityRequestWrapper secrequest = (SecurityRequestWrapper)((MultipartRequestWrapper)request).getRequest();
         UploadedFileItem item = secrequest.getMultipartParameter(paramName);
         if (item != null) {
            fileName = item.getFileName();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return fileName;
   }

   public static Hashtable getFilesFromRequest(HttpServletRequest request, String paramName) {
      Hashtable filesHash = new Hashtable();

      try {
         SecurityRequestWrapper secrequest = (SecurityRequestWrapper)((MultipartRequestWrapper)request).getRequest();
         List items = secrequest.getMultipartParameters(paramName);
         int x = 0;
         File[] files = new File[items.size()];
         String[] fileNames = new String[items.size()];

         for (int i = 0; i < items.size(); i++) {
            UploadedFileItem item = (UploadedFileItem)items.get(i);
            File file = item.getUploadedFile();
            String fileName = item.getFileName();
            fileNames[x] = fileName;
            files[x++] = file;
         }

         filesHash.put("FILES", files);
         filesHash.put("FILE_NAMES", fileNames);
      } catch (Exception var12) {
         Properties statusProps = (Properties)request.getAttribute("statusProps");
         if (statusProps != null && statusProps.get("STATUS_MESSAGE") != null && statusProps.get("STATUS_MESSAGE") != "") {
            throw new IAMSecurityException((String)statusProps.get("STATUS_MESSAGE"));
         }

         var12.printStackTrace();
      }

      return filesHash;
   }
}
