package com.manageengine.ads.fw.logparser.parser.file;

import com.manageengine.ads.fw.logparser.parser.beans.FileDetailsBean;
import com.manageengine.ads.fw.logparser.util.ParserFormatUtil;
import java.util.ArrayList;

public class IISFileParser extends FileParser {
   public IISFileParser(FileProperties fileProperties, ExtractedResultListener resultHandlerInterface) throws Exception {
      super(fileProperties, resultHandlerInterface);
   }

   public ArrayList<FileDetailsBean> parseIISWebFile(Long skipLine, ArrayList<String> dynamicPatterns) throws Exception {
      Long formatId = ParserFormatUtil.getFormatId("iis_w3cweb");
      return super.parseFile(formatId, skipLine, dynamicPatterns);
   }

   public ArrayList<FileDetailsBean> parseIISFTPFile(Long skipLine, ArrayList<String> dynamicPatterns) throws Exception {
      Long formatId = ParserFormatUtil.getFormatId("iis_w3cftp");
      return super.parseFile(formatId, skipLine, dynamicPatterns);
   }
}
