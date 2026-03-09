package com.manageengine.ads.fw.common.export.itext.design;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.FontSelector;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.Color;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultPageEventHandler extends PdfPageEventHelper {
   private static final Logger LOGGER = Logger.getLogger(DefaultPageEventHandler.class.getName());
   public Font font = new Font(1);
   public PdfPTable headTable = null;
   public String footerText;
   public DefaultITextDesign defaultITextDesign = new DefaultITextDesign();

   public DefaultPageEventHandler() {
      this.headTable = new PdfPTable(1);
   }

   public DefaultPageEventHandler(Font font, String heading) {
      this(font, heading, null);
   }

   public DefaultPageEventHandler(Font font, String heading, String footerText) {
      this(font, heading, ObjectFactory.getServiceProperty("productName", ""), footerText, false);
   }

   public DefaultPageEventHandler(Font font, String heading, String productName, String footerText) {
      this(font, heading, productName, footerText, false);
   }

   public DefaultPageEventHandler(Font font, String heading, String productName, String footerText, boolean useDefaultFontColor) {
      try {
         this.setFont(font);
         this.footerText = footerText;
         this.headTable = new PdfPTable(2);
         this.headTable.setTotalWidth(PageSize.A4.getWidth() - 40.0F);
         this.headTable.setWidths(new int[]{50, 50});
         this.headTable.addCell(this.getCell(heading, useDefaultFontColor ? font.getColor() : new Color(199, 7, 7), 12, 0));
         this.headTable.addCell(this.getCell(productName, useDefaultFontColor ? font.getColor() : new Color(58, 157, 6), 12, 2));
         this.headTable.completeRow();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception Occurred", (Throwable)var7);
      }
   }

   public void setFont(Font font) {
      this.font = font;
   }

   public Font getFont() {
      return this.font.getBaseFont() != null ? new Font(this.font.getBaseFont()) : FontFactory.getFont(this.font.getFamilyname());
   }

   public void onStartPage(PdfWriter pdfWriter, Document document) {
      if (document.getPageNumber() > 1 && this.headTable != null) {
         try {
            PdfContentByte canvas = pdfWriter.getDirectContent();
            canvas.saveState();
            this.headTable.writeSelectedRows(0, -1, 20.0F, document.getPageSize().getHeight() - 10.0F, canvas);
            canvas.restoreState();
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception Occurred", (Throwable)var4);
         }
      }
   }

   public void onEndPage(PdfWriter pdfWriter, Document document) {
      if (document.getPageNumber() > 1) {
         try {
            PdfContentByte canvas = pdfWriter.getDirectContent();
            canvas.saveState();
            PdfPTable footerTable;
            if (this.footerText != null) {
               footerTable = new PdfPTable(2);
               footerTable.setTotalWidth(document.getPageSize().getWidth() - 40.0F);
               footerTable.setWidths(new int[]{50, 50});
               footerTable.addCell(this.getCell(this.footerText, new Color(0, 0, 0), 8, 0, true));
            } else {
               footerTable = new PdfPTable(1);
               footerTable.setTotalWidth(document.getPageSize().getWidth() - 40.0F);
               footerTable.setWidths(new int[]{100});
            }

            footerTable.addCell(this.getCell(String.valueOf(document.getPageNumber()), new Color(0, 0, 0), 8, 2, true));
            footerTable.completeRow();
            footerTable.writeSelectedRows(0, -1, 20.0F, 40.0F, canvas);
            canvas.restoreState();
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Exception Occurred", (Throwable)var5);
         }
      }
   }

   private PdfPCell getCell(String text, Color color, int fontSize, int alignment) throws Exception {
      return this.getCell(text, color, fontSize, alignment, false);
   }

   private PdfPCell getCell(String text, Color color, int fontSize, int alignment, boolean isFooter) throws Exception {
      PdfPCell cell = new PdfPCell();
      FontSelector selector = this.defaultITextDesign.getFontSelector(fontSize, color);
      cell.setPhrase(selector.process(text));
      cell.setBorder(0);
      if (isFooter) {
         cell.setBorderWidthTop(0.2F);
      }

      cell.setFixedHeight(20.0F);
      cell.setHorizontalAlignment(alignment);
      return cell;
   }
}
