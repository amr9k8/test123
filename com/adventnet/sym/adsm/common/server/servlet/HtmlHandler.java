package com.adventnet.sym.adsm.common.server.servlet;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.Servlet;
import javax.servlet.ServletConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;

public class HtmlHandler extends HttpServlet implements Servlet {
   private static final Logger LOGGER = Logger.getLogger(HtmlHandler.class.getName());

   public static final byte[] readFile(String strFile) throws IOException {
      int nSize = 32768;
      byte[] pBuffer = new byte[nSize];
      BufferedInputStream inStream = null;
      int nPos = 0;

      try {
         inStream = new BufferedInputStream(new FileInputStream(strFile), nSize);

         for (nPos += inStream.read(pBuffer, nPos, nSize - nPos); nPos == nSize; nPos += inStream.read(pBuffer, nPos, nSize - nPos)) {
            byte[] pTemp = pBuffer;
            nSize *= 2;
            pBuffer = new byte[nSize];
            System.arraycopy(pTemp, 0, pBuffer, 0, nPos);
         }
      } finally {
         inStream.close();
      }

      if (nPos == 0) {
         return "".getBytes();
      } else {
         byte[] pData = new byte[nPos];
         System.arraycopy(pBuffer, 0, pData, 0, nPos);
         return pData;
      }
   }

   public static String replaceResourceBundle(String message, AdventNetResourceBundle rb) {
      String groupString = "";
      StringBuffer sbf = new StringBuffer();
      Pattern pattern = Pattern.compile("\\$\\{([^\\}]*).");
      Matcher matcher = pattern.matcher(message);

      while (matcher.find()) {
         groupString = matcher.group(1);
         if ("requestContextPath".equals(groupString)) {
            groupString = SDInstallUtil.getContextPathName(null);
         } else {
            groupString = (String)rb.handleGetObject(groupString);
         }

         matcher.appendReplacement(sbf, groupString);
      }

      matcher.appendTail(sbf);
      return sbf.toString();
   }

   public void init(ServletConfig config) {
   }

   public void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
      String requestURI = req.getRequestURI();
      requestURI = requestURI.replaceFirst(req.getContextPath(), "");
      if (requestURI.equals("/webclient/index.html")) {
         this.doGet(req, res);
      }
   }

   public void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
      res.setContentType("Text/Html");
      PrintWriter out = res.getWriter();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(req);
      LOGGER.log(Level.INFO, "<br> Virtual Path : " + req.getServletPath());
      String resourceFileName = req.getRealPath(req.getServletPath());
      LOGGER.log(Level.INFO, "<br> Real Path : " + resourceFileName);
      File propFile = new File(resourceFileName);
      if (propFile.exists() && propFile.isFile()) {
         String fileContentType = SecurityUtil.getMimeTypeUsingTika(propFile, resourceFileName);
         if (!"application/xhtml+xml".equalsIgnoreCase(fileContentType)) {
            res.setContentType(fileContentType);
         }

         Credential cred = AuthUtil.getUserCredential();
         HttpSession session = req.getSession();
         DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
         if (bean != null) {
            String var10000 = (String)bean.get("USERNAME");
         } else {
            Object var16 = null;
         }

         String resourceFile = resourceFileName.toLowerCase();
         if (resourceFile.indexOf("passwordpolicy") != -1) {
            res.sendError(404);
         }

         LOGGER.log(Level.INFO, "<br>ResourceFileName : " + resourceFileName);
         byte[] bytes = readFile(resourceFileName);
         String html = new String(bytes);
         html = replaceResourceBundle(html, rb);
         out.write(html);
      } else {
         res.sendError(404);
      }
   }
}
