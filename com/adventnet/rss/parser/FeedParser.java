package com.adventnet.rss.parser;

import com.adventnet.rss.core.ChannelBuilderIF;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ParseException;
import com.adventnet.rss.core.RssParserIF;
import com.adventnet.rss.core.UnsupportedFormatException;
import com.adventnet.rss.impl.ChannelBuilder;
import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jdom.Document;
import org.jdom.Element;
import org.jdom.JDOMException;
import org.jdom.input.SAXBuilder;
import org.xml.sax.InputSource;

public class FeedParser implements RssParserIF {
   private static Log logger = LogFactory.getLog(
      FeedParser.class$com$adventnet$rss$parser$RSS_0_91_Parser == null
         ? (FeedParser.class$com$adventnet$rss$parser$RSS_0_91_Parser = class$("com.adventnet.rss.parser.RSS_0_91_Parser"))
         : FeedParser.class$com$adventnet$rss$parser$RSS_0_91_Parser
   );
   // $VF: synthetic field
   static Class class$com$adventnet$rss$parser$RSS_0_91_Parser;

   public ChannelIF parse(InputStream stream) throws IOException, ParseException {
      return this.parse(new ChannelBuilder(), new InputSource(stream));
   }

   private ChannelIF parse(ChannelBuilderIF cBuilder, InputSource inpSource) throws IOException, ParseException {
      SAXBuilder saxBuilder = new SAXBuilder(false);

      try {
         Document doc = saxBuilder.build(inpSource);
         return this.parse(cBuilder, doc);
      } catch (JDOMException var6) {
         var6.printStackTrace();
         throw new ParseException(var6);
      }
   }

   private synchronized ChannelIF parse(ChannelBuilderIF cBuilder, Document doc) throws ParseException {
      if (cBuilder == null) {
         throw new RuntimeException("Without builder no channel can be created.");
      } else {
         logger.debug("start parsing.");
         Element root = doc.getRootElement();
         String rootElement = root.getName().toLowerCase();
         if (rootElement.startsWith("rss")) {
            String rssVersion = root.getAttribute("version").getValue();
            if (rssVersion.indexOf("0.91") >= 0) {
               logger.info("Channel uses RSS root element (Version 0.91).");
               return RSS_0_91_Parser.parse(cBuilder, root);
            }

            if (rssVersion.indexOf("0.92") >= 0) {
               logger.info("Channel uses RSS root element (Version 0.92).");
               return RSS_0_91_Parser.parse(cBuilder, root);
            }

            if (rootElement.indexOf("0.93") < 0) {
               if (rootElement.indexOf("0.94") >= 0) {
                  logger.info("Channel uses RSS root element (Version 0.94).");
                  logger.warn("RSS 0.94 not fully supported yet, will use RSS 2.0");
                  return RSS_2_0_Parser.parse(cBuilder, root);
               }

               if (rssVersion.indexOf("2.0") < 0 && !rssVersion.equals("2")) {
                  throw new UnsupportedFormatException("Unsupported RSS version [" + rssVersion + "].");
               }

               logger.info("Channel uses RSS root element (Version 2.0).");
               return RSS_2_0_Parser.parse(cBuilder, root);
            }

            logger.info("Channel uses RSS root element (Version 0.93).");
            logger.warn("RSS 0.93 not fully supported yet, fall back to 0.91.");
         } else if (rootElement.indexOf("rdf") >= 0) {
            return RSS_1_0_Parser.parse(cBuilder, root);
         }

         throw new UnsupportedFormatException("Unsupported root element [" + rootElement + "].");
      }
   }

   // $VF: synthetic method
   static Class class$(String x0) {
      try {
         return Class.forName(x0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
