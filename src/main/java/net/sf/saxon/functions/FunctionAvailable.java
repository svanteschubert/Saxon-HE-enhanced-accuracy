////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
// Copyright (c) 2018-2026 Saxonica Limited
// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
// If a copy of the MPL was not distributed with this file, You can obtain one at http://mozilla.org/MPL/2.0/.
// This Source Code Form is "Incompatible With Secondary Licenses", as defined by the Mozilla Public License, v. 2.0.
////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

package net.sf.saxon.functions;

import net.sf.saxon.expr.*;
import net.sf.saxon.expr.parser.ContextItemStaticInfo;
import net.sf.saxon.expr.parser.ExpressionVisitor;
import net.sf.saxon.expr.parser.RetainedStaticContext;
import net.sf.saxon.om.*;
import net.sf.saxon.str.StringTool;
import net.sf.saxon.style.StylesheetPackage;
import net.sf.saxon.trans.SymbolicName;
import net.sf.saxon.trans.XPathException;
import net.sf.saxon.value.BooleanValue;
import net.sf.saxon.value.NumericValue;

/**
 * This class implements the XSLT function-available functions.
 */

public class FunctionAvailable extends SystemFunction {

    @Override
    public Expression makeFunctionCall(Expression... arguments) {
        PackageData pack = getRetainedStaticContext().getPackageData();
        if (pack instanceof StylesheetPackage) {
            ((StylesheetPackage) pack).setRetainUnusedFunctions();
        }
        return super.makeFunctionCall(arguments);
    }

    /**
     * Allow the function to create an optimized call based on the values of the actual arguments
     *
     * @param visitor     the expression visitor
     * @param contextInfo information about the context item
     * @param arguments   the supplied arguments to the function call
     * @return either a function call on this function, or an expression that delivers
     * the same result, or null indicating that no optimization has taken place
     * @throws net.sf.saxon.trans.XPathException if an error is detected
     */
    @Override
    public Expression makeOptimizedFunctionCall(ExpressionVisitor visitor, ContextItemStaticInfo contextInfo, Expression... arguments) throws XPathException {

        // Note, the LATE property is set in the function details to avoid the function being evaluated by the preEvaluate() call.
        // This is because the full static context is needed, not the (smaller) RetainedStaticContext. Instead, pre-evaluation
        // for calls with fixed arguments is done during the optimization phase, which makes the full static context available.

        if (arguments[0] instanceof Literal && (arguments.length == 1 || arguments[1] instanceof Literal)) {
            String lexicalQName = ((StringLiteral) arguments[0]).stringify();
            StaticContext env = visitor.getStaticContext();
            boolean b = false;

            QNameParser qp = new QNameParser(getRetainedStaticContext())
                    .withAcceptEQName(true, env.getXPathVersion())
                    .withErrorOnBadSyntax("XTDE1400")
                    .withErrorOnUnresolvedPrefix("XTDE1400");

            StructuredQName functionName = qp.parse(lexicalQName, env.getDefaultFunctionNamespace());

            if (env.getConfiguration().isDisabledFunction(functionName)) {
                return Literal.makeLiteral(BooleanValue.FALSE);
            }

            int minArity = 0;
            int maxArity = 20;
            if (getArity() == 2) {
                NumericValue arg2 = ((NumericValue) arguments[1].evaluateItem(env.makeEarlyEvaluationContext()));
                if (arg2 != null) {
                    // empty sequence is allowed in 4.0
                    minArity = arg2.signum() == 0 ? 0 : arg2.asSubscript();
                    maxArity = minArity;
                    if (minArity == -1) {
                        // negative or beyond the range of an int: no such function
                        return Literal.makeLiteral(BooleanValue.FALSE);
                    }
                }
            }

            for (int i = minArity; i <= maxArity; i++) {
                SymbolicName.F sn = new SymbolicName.F(functionName, i);
                if (env.getFunctionLibrary().isAvailable(sn, env.getImportedSchema(), env.getXPathVersion())) {
                    b = true;
                    break;
                }
            }

            return Literal.makeLiteral(BooleanValue.get(b));
        } else {
            return null;
        }
    }

    private boolean isFunctionAvailable(String lexicalName, RetainedStaticContext rsc, int arity, XPathContext context) throws XPathException {
        if (arity == -1) {
            for (int i = 0; i < 20; i++) {
                if (isFunctionAvailable(lexicalName, rsc, i, context)) {
                    return true;
                }
            }
            return false;
        }
        StructuredQName qName;
        try {
            if (NameChecker.isValidNCName(StringTool.codePoints(lexicalName))) {
                // we're in XSLT, where the default namespace for functions can't be changed
                qName = new StructuredQName("", NamespaceUri.FN, lexicalName);
            } else {
                qName = StructuredQName.fromLexicalQName(lexicalName,
                        false, StructuredQName.QUPL,
                        getRetainedStaticContext());
            }
        } catch (XPathException e) {
            throw e.withErrorCode("XTDE1400").withXPathContext(context);
        }

        if (context.getConfiguration().isDisabledFunction(qName)) {
            return false;
        }

        final FunctionLibrary lib = context.getController().getExecutable().getFunctionLibrary();
        SymbolicName.F sn = new SymbolicName.F(qName, arity);
        // TODO: reinstate something along these lines. Removed because it doesn't build in HE 9.8
//        if (known && qName.hasURI(NamespaceConstant.FN) && !context.getConfiguration().getEditionCode().equals(edition)) {
//            // Target environment differs from compile-time environment: some functions might not be available
//            BuiltInFunctionSet.Entry details = XPath31HOFunctionSet.getInstance().getFunctionDetails(qName.getLocalPart(), sn.getArity());
//            if (details != null) {
//                if (((details.applicability & BuiltInFunctionSet.HOF) != 0) && ("HE".equals(edition) || "JS".equals(edition))) {
//                    return false;
//                }
//                // TODO: some further functions are not available in SaxonJS
//            }
//        }
        return lib.isAvailable(sn, rsc.getImportedSchema(), rsc.getPackageData().getHostLanguageVersion());
    }

    /**
     * Evaluate the expression
     *
     * @param context   the dynamic evaluation context
     * @param arguments the values of the arguments, supplied as SequenceIterators
     * @return the result of the evaluation, in the form of a SequenceIterator
     * @throws net.sf.saxon.trans.XPathException
     *          if a dynamic error occurs during the evaluation of the expression
     */
    @Override
    public BooleanValue call(XPathContext context, Sequence[] arguments) throws XPathException {
        String lexicalQName = arguments[0].head().getStringValue();
        int arity = -1;
        if (arguments.length == 2) {
            NumericValue arg2 = ((NumericValue) arguments[1].head());
            if (arg2 != null) {
                // Empty sequence is allowed in 4.0
                arity = arg2.signum() == 0 ? 0 : arg2.asSubscript();
                if (arity == -1) {
                    // negative or beyond the range of an int: no such function
                    return BooleanValue.FALSE;
                }
            }
        }
        return BooleanValue.get(
                isFunctionAvailable(lexicalQName, getRetainedStaticContext(), arity, context));
    }
}

