package com.manageengine.ads.fw.common.export.itext.design;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.FontSelector;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEvent;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.Image;
import java.util.HashMap;
import org.json.JSONObject;

public interface ITextDesign {
   HashMap<String, FontSelector> FONT_SELECTOR_MAP = new HashMap<>();
   String FONTS = ObjectFactory.getServiceProperty(
      "ads.export.fonts", "KozMinPro-Regular,UniJIS-UCS2-H,STSong-Light,UniGB-UCS2-H,HYSMyeongJo-Medium,UniKS-UCS2-H"
   );

   PdfPageEvent getPageEventHandler(JSONObject var1);

   void fillIndexPage(Document var1, PdfWriter var2, JSONObject var3) throws Exception;

   void addTitle(Document var1, ExportItem var2, PdfWriter var3) throws Exception;

   void addTitle(Document var1, String var2) throws Exception;

   void addImageToDocument(Document var1, PdfWriter var2, Image var3, JSONObject var4) throws Exception;

   PdfPTable initNewTable(Document var1, JSONObject var2) throws Exception;

   void populateTable(PdfPTable var1, Document var2, PdfWriter var3, JSONObject var4, int var5, JSONObject var6) throws Exception;

   void completeTable(PdfPTable var1, Document var2, PdfWriter var3, JSONObject var4) throws Exception;

   void fillWithNoData(Document var1) throws Exception;

   void setFont(Font var1);

   Font getFont();

   void handleCustomItemType(Document var1, Font var2, ExportItem var3, PdfWriter var4) throws Exception;
}
