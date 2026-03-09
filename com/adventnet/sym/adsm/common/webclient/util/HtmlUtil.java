package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.servlet.HtmlHandler;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.htmlparser.Node;
import org.htmlparser.NodeFilter;
import org.htmlparser.Parser;
import org.htmlparser.filters.TagNameFilter;
import org.htmlparser.nodes.TagNode;
import org.htmlparser.util.NodeList;
import org.htmlparser.visitors.TagFindingVisitor;

public class HtmlUtil {
   private static String imageDir = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "webapps"
      + File.separator
      + "adssp"
      + File.separator;
   private static Logger logger = Logger.getLogger(HtmlUtil.class.getName());

   public static String parseHtmlContent(HttpServletRequest request, String content, String type, String hideLogonForm) {
      return parseHtmlContent(request, content, type, hideLogonForm, true);
   }

   public static String parseHtmlContent(HttpServletRequest request, String content, String type, String hideLogonForm, boolean isToRead) {
      String res = content;

      try {
         Parser parser = new Parser();
         if (isToRead) {
            parser = new Parser(content);
         } else {
            parser.setInputHTML(content);
         }

         parser.setEncoding(System.getProperty("file.encoding"));
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String logonMsg = rb.getString("adssp.admin.customize.logon.drag_drop_frame_msg");
         HtmlVisitor visitor = new HtmlVisitor(type, logonMsg, hideLogonForm);
         NodeList nList = parser.parse(null);
         nList.visitAllNodesWith(visitor);
         res = nList.toHtml();
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return res;
   }

   public static String storeFile(File formFile, String... args) throws Exception {
      try {
         String imageLocation = imageDir;
         if (!"".equals(args[1])) {
            imageLocation = imageDir + args[1];
         }

         return FileUtil.storeFile(formFile, imageLocation, imageLocation + args[0], WHITE_LISTED_FILE_PATHS.LOGON_LAYOUT);
      } catch (Exception var3) {
         throw var3;
      }
   }

   public static ArrayList getConfiguredElements(String filePath) {
      ArrayList divList = new ArrayList();
      Parser pr = null;
      NodeList nl = null;

      try {
         pr = new Parser(filePath);
         pr.setEncoding(System.getProperty("file.encoding"));
         NodeFilter nf = new TagNameFilter("div");
         nl = pr.extractAllNodesThatMatch(nf);

         for (int i = 0; i < nl.size(); i++) {
            Node nd = nl.elementAt(i);
            String objType = ((TagNode)nd).getAttribute("objType");
            if ("textArea".equals(objType)) {
               String divId = ((TagNode)nd).getAttribute("id");
               divList.add(divId);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return divList;
   }

   public static String getLogonCustomizationFilePath() {
      String productHomeDir = System.getProperty("server.home");
      return productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "html" + File.separator + "DragnDropLogin.html";
   }

   public static void setLogonOnDULPage(Properties p) {
      FileOutputStream fos = null;
      OutputStreamWriter osr = null;
      BufferedWriter out = null;

      try {
         String res = null;
         String filePath = getLogonCustomizationFilePath();
         Parser parser = new Parser(filePath);
         parser.setEncoding(System.getProperty("file.encoding"));
         DULUpdateVisitor visitor = new DULUpdateVisitor("update", p);
         NodeList nList = parser.parse(null);
         nList.visitAllNodesWith(visitor);
         res = nList.toHtml();
         fos = new FileOutputStream(filePath);
         osr = new OutputStreamWriter(fos, System.getProperty("file.encoding"));
         out = new BufferedWriter(osr);
         out.write(res);
      } catch (Exception var25) {
         var25.printStackTrace();
      } finally {
         if (out != null) {
            try {
               out.close();
            } catch (Exception var24) {
               var24.printStackTrace();
            }
         }

         if (osr != null) {
            try {
               osr.close();
            } catch (Exception var23) {
               var23.printStackTrace();
            }
         }

         if (fos != null) {
            try {
               fos.close();
            } catch (Exception var22) {
               var22.printStackTrace();
            }
         }
      }
   }

   public static String htmlUnescape(String str) {
      if (str != null) {
         String[] keys = new String[]{"&gt;", "&lt;", "&quot;", "&#39;", "&amp;"};
         String[] vals = new String[]{">", "<", "\"", "'", "&"};

         for (int i = 0; i < keys.length; i++) {
            String s = keys[i];
            if (str.contains(s)) {
               str = str.replaceAll(s, vals[i]);
            }
         }
      }

      return str;
   }

   public static String htmlEscape(String str) {
      if (str != null) {
         String[] keys = new String[]{"&", ">", "<", "\""};
         String[] vals = new String[]{"&amp;", "&gt;", "&lt;", "&quot;"};

         for (int i = 0; i < keys.length; i++) {
            String s = keys[i];
            if (str.contains(s)) {
               str = str.replaceAll(s, vals[i]);
            }
         }
      }

      return str;
   }

   public static String replaceIframe(HttpServletRequest request, String fileName, String redirectURL) {
      String ret = null;

      try {
         String basepath = request.getSession().getServletContext().getRealPath("/");
         String filePath = basepath + "html" + File.separator + fileName;
         String fileContent = getBodyContent(filePath, redirectURL);
         ret = HtmlHandler.replaceResourceBundle(fileContent, ResourceBundleMgr.getInstance().getBundle(request));
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return ret;
   }

   private static String getBodyContent(String url, String redirectURL) {
      String htmlString = null;

      try {
         String[] tagsBeingChecked = new String[]{"IFRAME"};
         Parser parser = new Parser(url);
         parser.setEncoding("UTF-8");
         NodeList list = parser.parse(new TagNameFilter("body"));
         TagFindingVisitor tagFinder = new TagFindingVisitor(tagsBeingChecked, true);
         list.visitAllNodesWith(tagFinder);
         int count = tagFinder.getTagCount(0);

         for (int j = 0; j < count; j++) {
            Node[] nodes = tagFinder.getTags(j);

            for (int i = 0; i < nodes.length; i++) {
               TagNode tn = (TagNode)nodes[i];
               if (tn.getAttribute("id").equalsIgnoreCase("domainLogin")) {
                  tn.setAttribute("src", redirectURL);
               }
            }
         }

         htmlString = list.toHtml();
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return htmlString;
   }

   public static Hashtable getShowLoginFrameDetail() {
      return getShowLoginFrameDetail(null);
   }

   public static Hashtable getShowLoginFrameDetail(String filePath) {
      Hashtable hash = new Hashtable();

      try {
         if (filePath == null) {
            filePath = FileUtil.WEBAPP_HOME + File.separator + "html" + File.separator + "DomainLogin.html";
         }

         String[] tagsBeingChecked = new String[]{"IFRAME"};
         Parser parser = new Parser(filePath);
         parser.setEncoding("UTF-8");
         NodeList list = parser.parse(new TagNameFilter("body"));
         TagFindingVisitor tagFinder = new TagFindingVisitor(tagsBeingChecked, true);
         list.visitAllNodesWith(tagFinder);
         int count = tagFinder.getTagCount(0);

         for (int j = 0; j < count; j++) {
            Node[] nodes = tagFinder.getTags(j);

            for (int i = 0; i < nodes.length; i++) {
               TagNode tn = (TagNode)nodes[i];
               if (tn.getAttribute("id").equalsIgnoreCase("domainLogin")) {
                  String customFrameSize = tn.getAttribute("customFrameSize");
                  if ("SMALL".equalsIgnoreCase(customFrameSize)) {
                     hash.put("SMALL_SIZE_FRAME", true);
                  }

                  String hideResetUnlock = tn.getAttribute("hideResetUnlockFrame");
                  if ("true".equalsIgnoreCase(hideResetUnlock)) {
                     hash.put("HIDE_RESET_UNLOCK_FRAME", true);
                  }

                  return hash;
               }
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return hash;
   }
}
