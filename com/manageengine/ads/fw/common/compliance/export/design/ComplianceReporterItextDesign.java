package com.manageengine.ads.fw.common.compliance.export.design;

import com.lowagie.text.Document;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.export.itext.design.DefaultITextDesign;
import org.json.JSONObject;

public class ComplianceReporterItextDesign extends DefaultITextDesign {
   @Override
   public void completeTable(PdfPTable table, Document document, PdfWriter pdfWriter, JSONObject params) throws Exception {
      float pageHeight = pdfWriter.getPageSize().getHeight();
      if (params != null && params.optBoolean("addPageBreak") && pageHeight - pdfWriter.getVerticalPosition(false) < 50.0F) {
         params.put("addPageBreak", false);
      }

      super.completeTable(table, document, pdfWriter, params);
   }
}
