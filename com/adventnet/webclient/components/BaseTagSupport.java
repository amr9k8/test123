package com.adventnet.webclient.components;

import com.adventnet.webclient.util.FrameWorkUtil;
import com.adventnet.webclient.util.ValueRetriever;
import java.io.IOException;
import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.jsp.JspTagException;
import javax.servlet.jsp.tagext.BodyTagSupport;

public class BaseTagSupport extends BodyTagSupport {
   public ValueRetriever retrieve;
   public FrameWorkUtil util;
   public String dataSource = null;
   protected HttpServletRequest request = null;

   public BaseTagSupport() {
      this.util = FrameWorkUtil.getInstance();
   }

   public void setDataSource(String dataSourceName) {
      this.dataSource = dataSourceName;
   }

   public int doStartTag() throws JspTagException {
      this.request = (HttpServletRequest)this.pageContext.getRequest();
      this.retrieve = new ValueRetriever(this.pageContext);
      this.setValue("RETRIEVER", this.retrieve);
      ServletContext context = this.pageContext.getServletContext();
      return 2;
   }

   public String getDataSource() {
      return this.dataSource;
   }

   public int doEndTag() throws JspTagException {
      try {
         this.bodyContent.writeOut(this.bodyContent.getEnclosingWriter());
         return 6;
      } catch (IOException var2) {
         throw new JspTagException(var2.getMessage());
      }
   }

   public Object getDataModel() throws JspTagException {
      Object data = null;
      if (this.dataSource != null) {
         data = this.pageContext.findAttribute(this.dataSource);
         if (data == null) {
            throw new JspTagException("The data could not be retrieved from the datasource");
         } else {
            return data;
         }
      } else {
         return data;
      }
   }
}
