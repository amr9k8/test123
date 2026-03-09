package com.adventnet.sym.adsm.common.webclient.util;

import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.htmlparser.Node;
import org.htmlparser.Tag;
import org.htmlparser.Text;
import org.htmlparser.tags.ImageTag;
import org.htmlparser.tags.TitleTag;
import org.htmlparser.visitors.NodeVisitor;

public class DULUpdateVisitor extends NodeVisitor {
   private String type = null;
   private Properties prop = null;
   private static Logger logger = Logger.getLogger(DULUpdateVisitor.class.getName());

   public DULUpdateVisitor(String type, Properties p) {
      this.type = type;
      this.prop = p;
   }

   public void visitTag(Tag tag) {
      String elemId = tag.getAttribute("id");
      String tagName = tag.getTagName();
      if ("updateLogo".equalsIgnoreCase(this.type) && "LogoDiv_Image".equalsIgnoreCase(elemId)) {
         String logo = (String)this.prop.get("LogoName");
         logger.log(Level.INFO, "Logo Name : " + logo);
         if (logo != null && !logo.equals("") && tag instanceof ImageTag) {
            ((ImageTag)tag).setImageURL(logo);
            Integer imageWidth = (Integer)this.prop.get("ImageWidth");
            Integer imageHeight = (Integer)this.prop.get("ImageHeight");
            if (imageWidth != -1 && imageHeight != -1) {
               ((ImageTag)tag).setAttribute("width", imageWidth.toString());
               ((ImageTag)tag).setAttribute("height", imageHeight.toString());
            } else {
               ((ImageTag)tag).removeAttribute("width");
               ((ImageTag)tag).removeAttribute("height");
            }
         }
      }
   }

   public void visitStringNode(Text string) {
      if ("updateTitle".equalsIgnoreCase(this.type)) {
         Node node = string.getParent();
         if (node instanceof TitleTag) {
            String title = (String)this.prop.get("title");
            logger.log(Level.INFO, "Title Name : " + title);
            string.setText(title);
         }
      }
   }
}
