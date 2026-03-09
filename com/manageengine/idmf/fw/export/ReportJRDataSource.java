package com.manageengine.idmf.fw.export;

import java.util.ArrayList;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;

public class ReportJRDataSource implements JRDataSource {
   private IDMReportExporter.ExportConfig exporter;
   private ArrayList<String[]> rows;
   private int index = -1;

   public ReportJRDataSource(ArrayList<String[]> rows, IDMReportExporter.ExportConfig exporter) {
      this.rows = rows;
      this.exporter = exporter;
   }

   public boolean next() throws JRException {
      return ++this.index < this.rows.size();
   }

   public Object getFieldValue(JRField jrField) throws JRException {
      String fieldName = jrField.getName();
      String[] values = this.rows.get(this.index);
      return values[Integer.valueOf(fieldName)];
   }
}
