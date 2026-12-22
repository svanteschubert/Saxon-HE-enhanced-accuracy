////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
// Copyright (c) 2018-2026 Saxonica Limited
// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
// If a copy of the MPL was not distributed with this file, You can obtain one at http://mozilla.org/MPL/2.0/.
// This Source Code Form is "Incompatible With Secondary Licenses", as defined by the Mozilla Public License, v. 2.0.
////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

package net.sf.saxon.serialize;

import net.sf.saxon.event.ProxyReceiver;
import net.sf.saxon.event.Receiver;
import net.sf.saxon.om.*;
import net.sf.saxon.s9api.Destination;
import net.sf.saxon.s9api.Location;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.str.UnicodeString;
import net.sf.saxon.trans.XPathException;
import net.sf.saxon.trans.XsltController;
import net.sf.saxon.type.SchemaType;

/**
 * This class is added to the output pipeline for the principal result destination for a transformation
 * if the transformation uses xsl:result-document instructions. It is there to deal with the possibility
 * that an xsl:result-document instruction will use the same output URI (or no output URI) in which case
 * it is defined to write to the principal output destination, but potentially with different serialization
 * parameters.
 * <p>If actual output is produced to the principal result destination, then this {@code PrincipalOutputGatekeeper}
 * will be marked as being "used by primary", which will cause any attempt to open a secondary result destination on the
 * same URI (either explicitly, or by omitting the {@code href} attribute, or by setting {@code href} to
 * a zero length string) as an error. Apart from this marker, the {@code PrincipalOutputGatekeeper} acts as
 * a pass-through filter for the output events.</p>
 * <p>If a secondary result destination is opened using the principal output URI (either explicitly or implicitly),
 * then the {@code PrincipalOutputGatekeeper} is marked as being "used by secondary", which will cause any
 * attempts to write events to the {@code PrincipalOutputGatekeeper} to fail. Secondary result output is not
 * actually directed through the gatekeeper; the gatekeeper is merely notified of its existence.</p>
 */

public class PrincipalOutputGatekeeper extends ProxyReceiver {

    private final XsltController controller;
    private boolean usedAsPrimaryResult = false;
    private boolean usedAsSecondaryResult = false;
    private boolean opened = false;
    private boolean closed = false;


    public PrincipalOutputGatekeeper(XsltController controller, Receiver next) {
        super(next);
        this.controller = controller;
    }

    @Override
    public void open() throws XPathException {
        if (closed) {
            String uri = getSystemId().equals(XsltController.ANONYMOUS_PRINCIPAL_OUTPUT_URI) ? "(no URI supplied)" : getSystemId();
            throw new XPathException(
                        "Cannot write more than one result document to the principal output destination: " + uri, "XTDE1490");
        }
        super.open();
        opened = true;
    }

    @Override
    public synchronized void startDocument(int properties) throws XPathException {
        if (!opened) {
            open();
        }
        useAsPrimary();
        nextReceiver.startDocument(properties);
    }

    @Override
    public void startElement(NodeName elemName, SchemaType type,
                             AttributeMap attributes, NamespaceMap namespaces,
                             Location location, int properties) throws XPathException {
        useAsPrimary();
        nextReceiver.startElement(elemName, type, attributes, namespaces, location, properties);
    }

    @Override
    public synchronized void characters(UnicodeString chars, Location locationId, int properties) throws XPathException {
        useAsPrimary();
        nextReceiver.characters(chars, locationId, properties);
    }

    @Override
    public void processingInstruction(String target, UnicodeString data, Location locationId, int properties) throws XPathException {
        useAsPrimary();
        nextReceiver.processingInstruction(target, data, locationId, properties);
    }

    @Override
    public void comment(UnicodeString chars, Location locationId, int properties) throws XPathException {
        useAsPrimary();
        nextReceiver.comment(chars, locationId, properties);
    }

    @Override
    public void append(Item item, Location locationId, int copyNamespaces) throws XPathException {
        useAsPrimary();
        nextReceiver.append(item, locationId, copyNamespaces);
    }

    private synchronized void useAsPrimary() throws XPathException {
        if (closed) {
            throw new XPathException(
                    "Cannot write to the principal output destination as it has already been closed: " + identifySystemId())
                    .withErrorCode("XTDE1490");
        }
        if (usedAsSecondaryResult) {
            throw new XPathException(
                    "Cannot write to the principal output destination as it has already been used by xsl:result-document: " + identifySystemId())
                    .withErrorCode("XTDE1490");
        }

        if (!usedAsPrimaryResult) {
            synchronized (controller) {
                // Make sure that we haven't already written to this URI in a secondary result,
                // and record this URI in the unavailable list so that a secondary result
                // can't subsequently write to it. Synchronize this block to make sure we
                // don't run afoul of threading issues. Bug #7216.
                DocumentKey key = new DocumentKey(identifySystemId());
                if (!controller.checkUniqueOutputDestination(key)) {
                    throw new XPathException(
                            "Cannot write to the principal output destination as it has already been used by xsl:result-document: " + identifySystemId())
                            .withErrorCode("XTDE1490");
                }
                controller.addUnavailableOutputDestination(key);
            }
        }
        usedAsPrimaryResult = true;
    }

    public synchronized void useAsSecondary() throws XPathException {
        if (usedAsPrimaryResult) {
            throw new XPathException(
                    "Cannot use xsl:result-document to write to a destination already used for the principal output: " + identifySystemId())
                    .withErrorCode("XTDE1490");
        }
        if (usedAsSecondaryResult) {
            throw new XPathException(
                    "Cannot write more than one xsl:result-document to the principal output destination: " + identifySystemId())
                    .withErrorCode("XTDE1490");
        }
        usedAsSecondaryResult = true;
    }

    public Receiver makeReceiver(SerializationProperties params) {
        try {
            Destination dest = controller.getPrincipalDestination();
            if (dest != null) {
                return dest.getReceiver(controller.makePipelineConfiguration(), params);
            }
        } catch (SaxonApiException e) {
            return null;
        }
        return null;
    }

    private String identifySystemId() {
        String uri = controller.getBaseOutputURI();
        return uri==null ? "(no URI supplied)" : uri;
    }


    @Override
    public void close() throws XPathException {
        if (usedAsSecondaryResult) {
            // Fix bug #7156. If a secondary result has been written to the same
            // destination as the primary result, this call closes the output stream
            // for the primary result. However, closing the XML Emitter has the side
            // effect of writing an XML declaration, which we don't want. So we issue
            // an abort request to everything on the pipeline, including the emitter,
            // which takes note and avoids generating the declaration.
            getPipelineConfiguration().abort(nextReceiver);
        }
        closed = true;
        nextReceiver.close();
    }

}

