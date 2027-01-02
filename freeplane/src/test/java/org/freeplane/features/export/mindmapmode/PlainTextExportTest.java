package org.freeplane.features.export.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.io.StringWriter;

import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

import org.junit.Test;

public class PlainTextExportTest {
	@Test
	public void textExportContainsNoVersion() throws Exception {
		Transformer transformer = TransformerFactory.newInstance().newTransformer(
			new StreamSource(getClass().getResourceAsStream("/xslt/mm2text.xsl")));
		StringWriter output = new StringWriter();

		transformer.transform(new StreamSource(new StringReader("<map version=\"freeplane 1.12.15\"><node TEXT=\"test\"/></map>")),
				new StreamResult(output));

		assertThat(output.toString()).startsWith("#MindMapExport"+System.lineSeparator()+System.lineSeparator()).contains("test").doesNotContain("1.12.15");
	}
}
