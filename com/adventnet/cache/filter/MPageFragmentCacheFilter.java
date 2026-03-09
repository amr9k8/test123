package com.adventnet.cache.filter;

import com.adventnet.cache.dataobject.PageDetailsObject;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public abstract class MPageFragmentCacheFilter extends MPageCacheFilter {
   private static final Logger LOG = Logger.getLogger(MPageFragmentCacheFilter.class.getName());

   @Override
   protected void writeContent(HttpServletRequest hreq, ServletResponse res, PageDetailsObject pdo) throws IOException {
      HttpServletResponse hres = (HttpServletResponse)res;
      byte[] fragContent = pdo.getUnCompressedBodyContent();
      String body = new String(fragContent, hres.getCharacterEncoding());
      LOG.log(Level.FINE, " Inside page fragment write ............. : ");
      hres.getWriter().write(body);
   }
}
