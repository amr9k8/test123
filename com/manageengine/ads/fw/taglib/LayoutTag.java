package com.manageengine.ads.fw.taglib;

import com.manageengine.ads.fw.layout.LayoutBean;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.jsp.JspException;
import javax.servlet.jsp.JspTagException;
import org.json.JSONObject;

public class LayoutTag extends com.manageengine.ads.fw.common.taglib.LayoutTag {
   public LayoutTag() {
   }

   private LayoutTag(HashMap attributesValue) {
      super(attributesValue);
   }

   public int doStartTag() throws JspException {
      try {
         if (this.params == null) {
            this.params = new JSONObject();
         }

         JSONObject layoutDataModel = new LayoutBean((HttpServletRequest)this.pageContext.getRequest()).getLayout(this.userId, this.layoutName);
         this.attributesValue.put("layoutId", layoutDataModel.optString("LAYOUT_ID", null));
         this.layoutTagId = this.getUniqueLayoutTagId();
         this.params.put("userId", this.userId);
         this.params.put("layoutTagId", this.layoutTagId);
         this.params.put("layoutName", this.layoutName);
         this.pageContext
            .getOut()
            .print(
               "<script>adsjQuery(document).ready(function(){LayoutUtil.triggerFunction('LoadLayout', '"
                  + CommonUtil.encodeJavaScript(this.params.toString())
                  + "')});</script>"
            );
         this.pageContext.getSession().setAttribute("layoutTag", this);
         return 0;
      } catch (Exception var2) {
         throw new JspTagException("LayoutTag: " + var2.getMessage());
      }
   }

   public static LayoutTag getLayoutTag(Long layoutUniqueId) {
      return new LayoutTag(attributeMap.get(layoutUniqueId));
   }
}
