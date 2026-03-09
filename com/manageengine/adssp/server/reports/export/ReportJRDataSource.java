package com.manageengine.adssp.server.reports.export;

import java.util.ArrayList;
import java.util.Hashtable;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONObject;

public class ReportJRDataSource implements JRDataSource {
   private int index = 0;
   private int test = -1;
   private ArrayList rows = null;
   private Hashtable multipleValuesSids = null;

   public ReportJRDataSource(ArrayList list, Hashtable hash) {
      this.rows = list;
      this.multipleValuesSids = hash;
   }

   public Object getFieldValue(JRField jRField) throws JRException {
      Object val = null;
      String fieldName = jRField.getName();
      int fname = Integer.parseInt(fieldName);
      JSONObject p = (JSONObject)this.rows.get(this.index);
      return p.optString(String.valueOf(fname), "");
   }

   public boolean next() throws JRException {
      this.test++;
      if (this.test != 0) {
         this.index++;
      }

      if (this.index == 0) {
         return this.index == 0;
      } else {
         return this.index != 0 && this.index < this.rows.size() ? this.index < this.rows.size() : this.index > this.rows.size();
      }
   }
}
