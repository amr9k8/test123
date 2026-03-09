package com.adventnet.rss.parser;

import com.adventnet.rss.core.ChannelBuilderIF;
import com.adventnet.rss.core.ChannelFormat;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ImageIF;
import com.adventnet.rss.core.ItemEnclosureIF;
import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemSourceIF;
import com.adventnet.rss.core.ParseException;
import com.adventnet.rss.core.TextInputIF;
import com.adventnet.rss.utils.ParserUtils;
import java.net.URL;
import java.util.Date;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jdom.Attribute;
import org.jdom.Element;

class RSS_0_91_Parser {
   private static Log logger = LogFactory.getLog(
      RSS_0_91_Parser.class$com$adventnet$rss$parser$RSS_0_91_Parser == null
         ? (RSS_0_91_Parser.class$com$adventnet$rss$parser$RSS_0_91_Parser = class$("com.adventnet.rss.parser.RSS_0_91_Parser"))
         : RSS_0_91_Parser.class$com$adventnet$rss$parser$RSS_0_91_Parser
   );
   // $VF: synthetic field
   static Class class$com$adventnet$rss$parser$RSS_0_91_Parser;

   static ChannelIF parse(ChannelBuilderIF cBuilder, Element root) throws ParseException {
      if (cBuilder == null) {
         throw new RuntimeException("Without builder no channel can be created.");
      } else {
         Date dateParsed = new Date();
         logger.debug("start parsing.");
         Element channel = root.getChild("channel");
         if (channel == null) {
            logger.warn("Channel element could not be retrieved from feed.");
            throw new ParseException("No channel element found in feed.");
         } else {
            ChannelIF chnl = cBuilder.createChannel(channel.getChildTextTrim("title"));
            chnl.setFormat(ChannelFormat.RSS_0_91);
            chnl.setDescription(channel.getChildTextTrim("description"));
            chnl.setSite(ParserUtils.getURL(channel.getChildTextTrim("link", null)));
            chnl.setLanguage(channel.getChildTextTrim("language"));

            for (Element item : channel.getChildren("item")) {
               Element elTitle = item.getChild("title");
               String strTitle = "<No Title>";
               if (elTitle != null) {
                  strTitle = elTitle.getTextTrim();
               }

               if (logger.isDebugEnabled()) {
                  logger.debug("Item element found (" + strTitle + ").");
               }

               Element elLink = item.getChild("link");
               String strLink = "";
               if (elLink != null) {
                  strLink = elLink.getTextTrim();
               }

               Element elDesc = item.getChild("description");
               String strDesc = "";
               if (elDesc != null) {
                  strDesc = elDesc.getTextTrim();
               }

               ItemIF rssItem = cBuilder.createItem(chnl, strTitle, strDesc, ParserUtils.getURL(strLink));
               rssItem.setFound(dateParsed);
               Element source = item.getChild("source");
               if (source != null) {
                  String sourceName = source.getTextTrim();
                  Attribute sourceAttribute = source.getAttribute("url");
                  if (sourceAttribute != null) {
                     String location = sourceAttribute.getValue().trim();
                     ItemSourceIF itemSource = cBuilder.createItemSource(rssItem, sourceName, location, null);
                     rssItem.setSource(itemSource);
                  }
               }

               Element enclosure = item.getChild("enclosure");
               if (enclosure != null) {
                  URL location = null;
                  String type = null;
                  int length = -1;
                  Attribute urlAttribute = enclosure.getAttribute("url");
                  if (urlAttribute != null) {
                     location = ParserUtils.getURL(urlAttribute.getValue().trim());
                  }

                  Attribute typeAttribute = enclosure.getAttribute("type");
                  if (typeAttribute != null) {
                     type = typeAttribute.getValue().trim();
                  }

                  Attribute lengthAttribute = enclosure.getAttribute("length");
                  if (lengthAttribute != null) {
                     try {
                        length = Integer.parseInt(lengthAttribute.getValue().trim());
                     } catch (NumberFormatException var27) {
                        logger.warn(var27);
                     }
                  }

                  ItemEnclosureIF itemEnclosure = cBuilder.createItemEnclosure(rssItem, location, type, length);
                  rssItem.setEnclosure(itemEnclosure);
               }
            }

            Element image = channel.getChild("image");
            if (image != null) {
               ImageIF rssImage = cBuilder.createImage(
                  image.getChildTextTrim("title"), ParserUtils.getURL(image.getChildTextTrim("url")), ParserUtils.getURL(image.getChildTextTrim("link"))
               );
               Element imgWidth = image.getChild("width");
               if (imgWidth != null) {
                  try {
                     rssImage.setWidth(Integer.parseInt(imgWidth.getTextTrim()));
                  } catch (NumberFormatException var26) {
                     logger.warn(var26);
                  }
               }

               Element imgHeight = image.getChild("height");
               if (imgHeight != null) {
                  try {
                     rssImage.setHeight(Integer.parseInt(imgHeight.getTextTrim()));
                  } catch (NumberFormatException var25) {
                     logger.warn(var25);
                  }
               }

               Element imgDescr = image.getChild("description");
               if (imgDescr != null) {
                  rssImage.setDescription(imgDescr.getTextTrim());
               }

               chnl.setImage(rssImage);
            }

            Element txtinp = channel.getChild("textinput");
            if (txtinp != null) {
               TextInputIF rssTextInput = cBuilder.createTextInput(
                  txtinp.getChild("title").getTextTrim(),
                  txtinp.getChild("description").getTextTrim(),
                  txtinp.getChild("name").getTextTrim(),
                  ParserUtils.getURL(txtinp.getChild("link").getTextTrim())
               );
               chnl.setTextInput(rssTextInput);
            }

            Element copyright = channel.getChild("copyright");
            if (copyright != null) {
               chnl.setCopyright(copyright.getTextTrim());
            }

            Element rating = channel.getChild("rating");
            if (rating != null) {
               chnl.setRating(rating.getTextTrim());
            }

            Element pubDate = channel.getChild("pubDate");
            if (pubDate != null) {
               chnl.setPubDate(ParserUtils.getDate(pubDate.getTextTrim()));
            }

            Element lastBuildDate = channel.getChild("lastBuildDate");
            if (lastBuildDate != null) {
               chnl.setLastBuildDate(ParserUtils.getDate(lastBuildDate.getTextTrim()));
            }

            Element docs = channel.getChild("docs");
            if (docs != null) {
               chnl.setDocs(docs.getTextTrim());
            }

            Element managingEditor = channel.getChild("managingEditor");
            if (managingEditor != null) {
               chnl.setCreator(managingEditor.getTextTrim());
            }

            Element webMaster = channel.getChild("webMaster");
            if (webMaster != null) {
               chnl.setPublisher(webMaster.getTextTrim());
            }

            Element cloud = channel.getChild("cloud");
            if (cloud != null) {
               String _port = cloud.getAttributeValue("port");
               int port = -1;
               if (_port != null) {
                  try {
                     port = Integer.parseInt(_port);
                  } catch (NumberFormatException var24) {
                     logger.warn(var24);
                  }
               }

               chnl.setCloud(
                  cBuilder.createCloud(
                     cloud.getAttributeValue("domain"),
                     port,
                     cloud.getAttributeValue("path"),
                     cloud.getAttributeValue("registerProcedure"),
                     cloud.getAttributeValue("protocol")
                  )
               );
            }

            chnl.setLastUpdated(dateParsed);
            return chnl;
         }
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
