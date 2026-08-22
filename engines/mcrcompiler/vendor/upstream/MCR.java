package mcrcompiler;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Vector;
import java.util.stream.Stream;

import net.sourceforge.interval.ia_math.RealInterval;

//API documentation available under docs/index.html 

//current issues
//interval arithmetic: No remainder/mod function, improper comparison function
//error reduction: building a new MCR object with error reduction, then building a new MCR object of any kind, then evaluating the first MCR object gives incorrect outputs

//fixed MCR engine so that given variable X 0, 1, 100, values calculated will be 0 to 99 (instead of 0 to 100).
//this means that error reduction substitution now gives identical output.

//todo:
//issue: interval sin(x^2) for x 0 to 1000 is incorrect, but for x 0 to 100 it is correct
/**
 * API that exposes Chain of Recurrences functionality. 
 * Can be used to compile and interpret a function, or generate java/byte/vhdl code that can be used
 * @author Eugene Zima
 * @author Alexei Karpenko
 * @author Adam Stecklov
 * @version 1.0
 */
public class MCR {
	private boolean errReduction = false ;
	String exp ;
	String var ;
	String lang ;
	String type ;
	int par = 2 ;
	int dsp = 864;
	private Class myNumClass = null ;
	private CRNum ZERO = null;
	private CRNum ONE = null;
	private CRNum NEG_ONE = null;
	private CROperator crOp ;
	private CRByteCode crCompByte ;
	//double[] res ;
	//CRNum [] nativeRes ;
	String btime = null ;
	String etime = null ;
	private Class c ;
	//private ArrayList<Double> listTemp = new ArrayList<Double>();
	int dimension ;
	private int [] errDifference = new int[10];
	boolean evaluated = false ;
	
	//keep the original expression and var just in case
	String originalExp ;
	String originalVar ;
	
	//overloading features
	/**
	 * 1 dimensional double array
	 * If your expression is 1 dimensional, the result will be stored here
	 */
	public double [] resd1 = null ;
	/**
	 * 2 dimensional double array
	 * If your expression is 2 dimensional, the result will be stored here
	 */
	public double [][] resd2 = null ;
	/**
	 * 3 dimensional double array
	 * If your expression is 3 dimensional, the result will be stored here
	 */
	public double [][][] resd3 = null;
	/**
	 * 4 dimensional double array
	 * If your expression is 4 dimensional, the result will be stored here
	 */
	public double [][][][] resd4 = null;
	/**
	 * 5 dimensional double array
	 * If your expression is 5 dimensional, the result will be stored here
	 */
	public double [][][][][] resd5 = null;
	/**
	 * 6 dimensional double array
	 * If your expression is 6 dimensional, the result will be stored here
	 */
	public double [][][][][][] resd6 = null;
	
	//overloading features
	/**
	 * 1 dimensional CRNUm array
	 * If your expression is 1 dimensional, the result will be stored here
	 * For Java computation ONLY
	 */
	public CRNum [] rescr1 = null ;
	/**
	 * 2 dimensional CRNUm array
	 * If your expression is 2 dimensional, the result will be stored here
	 * For Java computation ONLY
	 */
	public CRNum [][] rescr2 = null ;
	/**
	 * 3 dimensional CRNUm array
	 * If your expression is 3 dimensional, the result will be stored here
	 * For Java computation ONLY
	 */
	public CRNum [][][] rescr3 = null;
	/**
	 * 4 dimensional CRNUm array
	 * If your expression is 4 dimensional, the result will be stored here
	 * For Java computation ONLY
	 */
	public CRNum [][][][] rescr4 = null;
	/**
	 * 5 dimensional CRNUm array
	 * If your expression is 5 dimensional, the result will be stored here
	 * For Java computation ONLY
	 */
	public CRNum [][][][][] rescr5 = null;
	/**
	 * 6 dimensional CRNUm array
	 * If your expression is 6 dimensional, the result will be stored here
	 * For Java computation ONLY
	 */
	public CRNum [][][][][][] rescr6 = null;

	/**
	 * Generate a new MCR object from an arithmetic expression, which can then be evaluated with the eval() command.
	 * This is the default constructor, which sets the compute type to Double. 
	 * @param exp The mathematical expression or function
	 * @param var Set of input variables for the expression, including start, end, and step size for each variable. Format is "letter(a-z variable),start value,step size, number of steps" for each variable. 
	 * For example, var = "x,0,0.1,100 y,5,1,20" denotes variable x starting from 0, and iterating 100 steps of size 0.1, and variable y starting from 5, taking 20 steps of size 1. 
	 * Takes 6 variables maximum, and 3 for an error correcting MCR
	 * @param lang Language to generate MCR build in, Choice between "java" or "byte" (bytecode). Byte will generate slower but interpret faster
	 */

	//first constructor: default number type = double if not specified 
	public MCR(String exp, String var, String lang) {
		this.originalExp = exp ;
		this.originalVar = var ;
		myNumClass = CRNumDouble.class ;
		ZERO = CRNumFactory.var(CRNumDouble.class, "ZERO");
		ONE = CRNumFactory.var(CRNumDouble.class, "ONE");
		NEG_ONE = CRNumFactory.var(CRNumDouble.class, "NEG_ONE");
		this.exp = exp.replaceAll(" ","") ;
		this.var = var ;
		this.type = "double" ;
		lang = lang.toLowerCase();
		this.lang = lang ;
		Parser myParser = new Parser(myNumClass);
		CRTable t = getVariableTable();
		if(lang=="java" || lang=="vhdl") {
			//build java 
			crOp = new CROperator();
			crOp.setParser(myParser);
			crOp.setExpression(exp);
			crOp.setTable(t);
			crOp.buildCR();
			btime = crOp.getBuildTime();
			dimension = crOp.dim ;
			return ;
		}
		else {
			//build bytecode
			crCompByte = new CRByteCode();
			crCompByte.setParser(myParser);
			crCompByte.setExpression(exp);
			crCompByte.setTable(t);
			crCompByte.buildCR();
			crCompByte.compile();
			long lTime = -System.currentTimeMillis();
			c = crCompByte.loadClass();
			lTime += System.currentTimeMillis();
			btime = String.valueOf(lTime) + " ms";
			return ;		
		}
	}
	/**
	 * Generate a new MCR object from an arithmetic expression, which can then be evaluated with the eval() command
	 * This alternate constructor allows you to specify the compute type. 
	 * Note that if setting type to bigint, all constants in expression and variable table must be integers. 
	 * @param exp The mathematical expression or function
	 * @param var Set of input variables for the expression, including start, end, and step size for each variable. Format is "letter(a-z variable),start value,step size, number of steps" for each variable. 
	 * For example, var = "x,0,0.1,100 y,5,1,20" denotes variable x starting from 0, and iterating 100 steps of size 0.1, and variable y starting from 5, taking 20 steps of size 1. 
	 * Takes 6 variables maximum, and 3 for an error correcting MCR
	 * @param lang Language to generate MCR build in, Choice between "java" or "byte" (bytecode). Byte will generate slower but interpret faster
	 * @param type Either "double" (floating point) or "bigint" (Big Integer: integers only) or "interval" (interval arithmetic).
	 * Note that bytecode is not compatible with interval arithmetic, and if it is set, it will compute in double type instead. 
	 */
	public MCR(String exp, String var, String lang, String type){
		this.originalExp = exp ;
		this.originalVar = var ;
		this.type = type.toLowerCase();
		Class temp = null ;
		if(this.type=="double") {
			temp = CRNumDouble.class ;
		}
		else if(this.type=="bigint"){
			temp = CRNumBigInteger.class ;
		}
		else {
			temp = CRNumInterval.class ;
		}
		myNumClass = temp ;
		ZERO = CRNumFactory.var(temp, "ZERO");
		ONE = CRNumFactory.var(temp, "ONE");
		NEG_ONE = CRNumFactory.var(temp, "NEG_ONE");
		this.exp = exp.replaceAll(" ","") ;
		this.var = var ;
		lang = lang.toLowerCase();
		this.lang = lang ;
		Parser myParser = new Parser(myNumClass);
		CRTable t = getVariableTable();
		if(lang=="java" || lang=="vhdl") {
			//build java 
			crOp = new CROperator();
			crOp.setParser(myParser);
			crOp.setExpression(exp);
			crOp.setTable(t);
			try {
				crOp.buildCR();
				dimension = crOp.dim ;
				btime = crOp.getBuildTime();
			} catch(NullPointerException e){
				System.out.println("Error: BigInt compute type accepts only integers in expression and var table");
				return ;
			}

			return ;
		}
		else {
			//build bytecode
			crCompByte = new CRByteCode();
			crCompByte.setParser(myParser);
			crCompByte.setExpression(exp);
			crCompByte.setTable(t);
			try {
				crCompByte.buildCR();
			} catch(NullPointerException e){
				System.out.println("Error: BigInt compute type accepts only integers in expression and var table");
				return ;
			}
			crCompByte.compile();
			long lTime = -System.currentTimeMillis();
			c = crCompByte.loadClass();
			lTime += System.currentTimeMillis();
			btime = String.valueOf(lTime) + " ms";
			return ;		
		}	
	}

	/**
	 * Generate a new MCR object from an arithmetic expression, which can then be evaluated with the eval() command
	 * This alternate constructor allows you to specify the compute type AND whether to reduce errors in exchange for reduced efficiency
	 * Reducing errors works with all compute types, and any dimension of expression.
	 * Note that if setting type to bigint, all constants in expression and variable table must be integers. 
	 * @param exp The mathematical expression or function
	 * @param var Set of input variables for the expression, including start, end, and step size for each variable. Format is "letter(a-z variable),start value,step size, number of steps" for each variable. 
	 * For example, var = "x,0,0.1,100 y,5,1,20" denotes variable x starting from 0, and iterating 100 steps of size 0.1, and variable y starting from 5, taking 20 steps of size 1. 
	 * Takes 6 variables maximum, and 3 for an error correcting MCR
	 * @param lang Language to generate MCR build in, Choice between "java" or "byte" (bytecode). Byte will generate slower but interpret faster
	 * @param type Either "double" (floating point) or "bigint" (Big Integer: integers only) or "interval" (interval arithmetic).
	 * @param reduceErrors boolean specifying whether to use error reducing technique to minimize size of arithmetic error
	 * Note that bytecode is not compatible with interval arithmetic, and if it is set, it will compute in double type instead. 
	 */
	public MCR(String exp, String var, String lang, String type, boolean reduceErrors){
		this.originalExp = exp ;
		this.originalVar = var ;
		this.type = type.toLowerCase();
		this.errReduction = reduceErrors ;
		this.lang = lang ;
		Class temp = null ;
		if(type.toLowerCase()=="double") {
			temp = CRNumDouble.class ;
		}
		else if(type.toLowerCase()=="bigint"){
			temp = CRNumBigInteger.class ;
		}
		else {
			temp = CRNumInterval.class ;
		}
		myNumClass = temp ;
		ZERO = CRNumFactory.var(temp, "ZERO");
		ONE = CRNumFactory.var(temp, "ONE");
		NEG_ONE = CRNumFactory.var(temp, "NEG_ONE");
		this.exp = exp.replaceAll(" ","") ;
		this.var = var ;
		//reduce errors by substituting each variable for a linear function c*i + j, if errReduction is set to TRUE
		if(reduceErrors){
			reduceErrorsSubstitution();
		}
		lang = lang.toLowerCase();
		Parser myParser = new Parser(myNumClass);
		CRTable t = getVariableTable();
		if(lang=="java" || lang=="vhdl") {
			//build java 
			crOp = new CROperator();
			crOp.setParser(myParser);
			crOp.setExpression(this.exp);
			crOp.setTable(t);
			try {
				crOp.buildCR();
				dimension = crOp.dim ;
				btime = crOp.getBuildTime();
			} catch(NullPointerException e){
				System.out.println("Error: BigInt compute type accepts only integers in expression and var table");
				return ;
			}

			return ;
		}
		else {
			//build bytecode
			crCompByte = new CRByteCode();
			crCompByte.setParser(myParser);
			crCompByte.setExpression(this.exp);
			crCompByte.setTable(t);
			try {
				crCompByte.buildCR();
			} catch(NullPointerException e){
				System.out.println("Error: BigInt compute type accepts only integers in expression and var table");
				return ;
			}
			crCompByte.compile();
			long lTime = -System.currentTimeMillis();
			c = crCompByte.loadClass();
			lTime += System.currentTimeMillis();
			btime = String.valueOf(lTime) + " ms";
			return ;		
		}	
	}

	/**
	 * Evaluate the arithmetic expression. Uses the lang chosen in the constructor (java/byte)
	 * This function evaluates the MCR, and stores the result in the corresponding array of dimensionality of the given expression.
	 * The result is stored in a public array accessible by yourMCRObject.resd# (where # refers to number of dimensions) for a double, and yourMCRObject.rescr# for the native CRtype 
	 * If using interval arithmetic, access rescr# because it exposes the real interval type. 
	 * Note that VHDL is not evaluatable. An MCR expression with VHDL will evaluate using Java.
	 */
	public void eval() {
		evaluated = true ;
		if(lang=="java" || lang=="vhdl") {
			evalJava();
		}
		else {
			evalByte();
		}
	}
	private void evalJava() {
		crOp.evaluate(errReduction,errDifference);
		//new: set the correct dimension return type
		if(!errReduction) {
			switch(dimension) {
			case 1:
				resd1 = crOp.d1Result ;
				rescr1 = crOp.cr1Result ;
				break ;
			case 2:
				resd2 = crOp.d2Result ;
				rescr2 = crOp.cr2Result ;
				break ;
			case 3:
				resd3 = crOp.d3Result ;
				rescr3 = crOp.cr3Result ;
				break ;
			case 4:
				resd4 = crOp.d4Result ;
				rescr4 = crOp.cr4Result ;
				break ;
			case 5:
				resd5 = crOp.d5Result ;
				rescr5 = crOp.cr5Result ;
				break ;
			case 6:
				resd6 = crOp.d6Result ;
				rescr6 = crOp.cr6Result ;
				break ;
			}			
		}
		else {
			switch(dimension) {
			case 2:
				resd1 = crOp.d1Result ;
				rescr1 = crOp.cr1Result ;
				break ;
			case 4:
				resd2 = crOp.d2Result ;
				rescr2 = crOp.cr2Result ;
				break ;
			case 6:
				resd3 = crOp.d3Result ;
				rescr3 = crOp.cr3Result ;
				break ;
			}
		}

//		if(nativeRes==null) {
//			return ;
//		}
//		res = new double[nativeRes.length];
//		for(int i = 0; i < nativeRes.length;i++) {
//			res[i] = nativeRes[i].doubleValue();
//		}
		//System.gc();
		//timing
		etime = crOp.getEvalTime();
		return ;
	}

	private void evalByte() {
		CRTable t = crCompByte.rVarTable ;
		Vector steps = new Vector();
		for(int i = 0; i < t.size(); i++) {
			steps.add(new Integer(t.get(i).getStepsNumber()));
		}
		int [] num_steps = new int [steps.size()];
		for(int i = 0; i < steps.size(); i++) {
			num_steps[i] = ((Integer)steps.get(i)).intValue();
		}
		if(c==null) {
			return ;
		}
		runClass(c, num_steps);
		//System.gc();
		return ;
	}

	/**
	 * Set start, end, and step variable. Will rebuild the CR tree
	 * @param var same as constructor var input
	 */
	public void setVar(String var){
		this.var = var ;
		if(lang=="java" || lang=="vhdl") {
			crOp.setTable(getVariableTable());
			crOp.buildCR();		
		}
		else {
			crCompByte.setTable(getVariableTable());
			crCompByte.buildCR();
			crCompByte.compile();
		}
		return ;
	}

	/**
	 * Set parallel value (for VHDL code). It is 2 by default
	 * @param par new parallel value
	 */
	public void setParallel(int par){
		this.par = par ;
		return ;
	}
	/**
	 * Set DSP value (for VHDL code). It is 864 by default
	 * @param dsp new DSP value
	 */
	public void setDSP(int dsp){
		this.dsp = dsp ;
		return ;
	}
	
	/**
	 * Returns the expression dimension
	 * @return int dimension of the expression (i.e, number of variables)
	 */
	public int getDimension() {
		return dimension ;
	}

	/**
	 * Used for diagnostic to check speed
	 * @return returns build time 
	 */
	public String buildTime() {
		return btime ;
	}

	/**
	 * Used for diagnostic to check speed
	 * @return returns eval time 
	 */
	public String evalTime() {
		return etime ;
	}
	
	/**
	 * Returns the last double value computed from expression
	 * @return double last computed from expression 
	 */
	@SuppressWarnings("null")
	public double getDoubleResult() {
		int temp_dim = dimension;
		if(errReduction) {
			temp_dim = temp_dim/2 ;
		}
		//System.out.println("dimension: " + temp_dim);
		switch(temp_dim) {
		case 1:
			return resd1[resd1.length-1];
		case 2:
			return resd2[resd2.length-1][resd2[0].length-1];
		case 3:
			return resd3[resd3.length-1][resd3[0].length-1][resd3[0][0].length-1];
		case 4:
			return resd4[resd4.length-1][resd4[0].length-1][resd4[0][0].length-1][resd4[0][0][0].length-1];
		case 5:
			return resd5[resd5.length-1][resd5[0].length-1][resd5[0][0].length-1][resd5[0][0][0].length-1][resd5[0][0][0][0].length-1];
		case 6:
			return resd6[resd6.length-1][resd6[0].length-1][resd6[0][0].length-1][resd6[0][0][0].length-1][resd6[0][0][0][0].length-1][resd6[0][0][0][0][0].length-1];

		}
		return (Double)null;
	}
	
	/**
	 * Returns the last CRNum value computed from expression
	 * Use this to get the last CRNum value for anything other than double type (for example, interval type is stored here)
	 * @return CRNum last computed from expression 
	 */
	public CRNum getNativeResult() {
		int temp_dim = dimension;
		if(errReduction) {
			temp_dim = temp_dim/2 ;
		}
		switch(temp_dim) {
		case 1:
			return rescr1[rescr1.length-1];
		case 2:
			return rescr2[rescr2.length-1][rescr2[0].length-1];
		case 3:
			return rescr3[rescr3.length-1][rescr3[0].length-1][rescr3[0][0].length-1];
		case 4:
			return rescr4[rescr4.length-1][rescr4[0].length-1][rescr4[0][0].length-1][rescr4[0][0][0].length-1];
		case 5:
			return rescr5[rescr5.length-1][rescr5[0].length-1][rescr5[0][0].length-1][rescr5[0][0][0].length-1][rescr5[0][0][0][0].length-1];
		case 6:
			return rescr6[rescr6.length-1][rescr6[0].length-1][rescr6[0][0].length-1][rescr6[0][0][0].length-1][rescr6[0][0][0][0].length-1][rescr6[0][0][0][0][0].length-1];

		}
		return (CRNum)null;
	}

	/**
	 * Generate code from MCR object's expression and variable table (given at construction). 
	 * Can generate code to std output or to file. Choice of java, byte (class file), or vhdl (vhd file). 
	 * @param lang language to output: (java, byte, or vhdl)
	 * @param output if given "print", will print to std out. If given "return", will return the method as a string. Otherwise, the given string is used as the generated file name. 
	 * @return String holding either a success or error message. 
	 */
	public String generateCode(String lang,String output) {
		lang = lang.toLowerCase();
		String result = null ;

		//file type mapping
		Map<String,String> ftype = new HashMap<String,String>(); 
		ftype.put("java", ".java"); 
		ftype.put("vhdl", ".vhd");
		ftype.put("byte", ".class");

		if(lang=="java") {
			Parser myParser = new Parser(myNumClass);
			CRCompiler crComp = new CRCompiler(myNumClass);
			crComp.setParser(myParser);
			crComp.setExpression(exp);
			CRTable myCRTable = getVariableTable();
			crComp.setTable(myCRTable);
			crComp.buildCR();
			if(type=="interval") {
				result = crComp.compile();
			}
			else {
				result = crComp.compileDoubleVersion();	
			}		
		}
		else if(lang=="byte") {
			Parser myParser = new Parser(myNumClass);
			CRByteCode crCompByte = new CRByteCode();
			crCompByte.setParser(myParser);
			crCompByte.setExpression(exp);
			CRTable myCRTable = getVariableTable();
			crCompByte.setTable(myCRTable);
			crCompByte.buildCR();
			result = crCompByte.compile();
		}
		else if(lang=="vhdl") {
			Parser myParser = new Parser(myNumClass);
			CRCompiler crComp = new CRCompiler(myNumClass);
			crComp.setDSP(dsp);
			crComp.setParallel(par);
			crComp.setParser(myParser);
			crComp.setExpression(exp);
			CRTable myCRTable = getVariableTableVHDL();
			crComp.setTable(myCRTable);
			crComp.buildCRVHDL(crComp.getParallel());
			result = crComp.vhdl();
		}
		else {
			return "Error: lang must be one of (java,byte,vhdl)";
		}
		output = output.toLowerCase();
		if(output=="print"){
			//print result
			System.out.println(result);
			return "Success: "+lang+" output printed to std out";	
		}
		else if(output=="return") {
			return result ;
		}
		else {
			//output code to a file
			try {
				String fName = output + ftype.get(lang);
				FileWriter outWriter = new FileWriter(fName);
				outWriter.write(result);
				outWriter.close();
				
			} catch (IOException e) {
				System.out.println("Failed to write to file");
			}
		}
		return ("Success: "+lang+" output saved to file " + output + ftype.get(lang));
	}

	private CRTable getVariableTable() {
		CRTable myCRTable = new CRTable();
		String variables = var ;
		int from = 0;
		int to = from;
		variables = variables.replaceAll(" ", "");
		String tempVar = ""+variables.charAt(0) ;
		for(int i = 1 ; i < variables.length() ; i++) {
			if(Character.isLetter(variables.charAt(i))){
				tempVar = tempVar + " " ;
			}
			tempVar += variables.charAt(i);
		}
		variables = tempVar ;

		while(from < variables.length()) {
			to = variables.indexOf(" ", from);
			if(to == -1) {
				to = variables.length();
			}
			String curr = variables.substring(from, to);

			if(curr.indexOf(",", 0) < 0) break;
			int index = 0;
			String sVar = curr.substring(0, curr.indexOf(",", index));
			index += sVar.length() + ",".length();
			String sFrom = curr.substring(index, curr.indexOf(",", index));
			index += sFrom.length() + ",".length();
			String sStep = curr.substring(index, curr.indexOf(",", index));
			index += sStep.length() + ",".length();
			String sNumSteps = curr.substring(index);

			myCRTable.put(new CRVariable(myNumClass, sVar, CRNumFactory.newNum(myNumClass, sFrom), CRNumFactory.newNum(myNumClass, sStep), Integer.parseInt(sNumSteps)-1));

			from = to + " ".length();
		}
		return myCRTable;
	}
	private CRTable getVariableTableVHDL() {
		CRTable myCRTable = new CRTable();
		String variables = var;
		int from = 0;
		int to = from;
		while(from < variables.length()) {
			to = variables.indexOf(" ", from);
			if(to == -1)
				to = variables.length();

			String curr = variables.substring(from, to);

			if(curr.indexOf(",", 0) < 0) break;
			int index = 0;
			String sVar = curr.substring(0, curr.indexOf(",", index));
			index += sVar.length() + ",".length();
			String sFrom = curr.substring(index, curr.indexOf(",", index));
			index += sFrom.length() + ",".length();
			String sStep = curr.substring(index, curr.indexOf(",", index));
			index += sStep.length() + ",".length();
			String sNumSteps = curr.substring(index);
			for (int i = 0; i < par; i++)
				myCRTable.put(new CRVariable(myNumClass, sVar + Integer.toString(i), CRNumFactory.newNum(myNumClass, Double.toString(Double.parseDouble(sFrom) + (i * Double.parseDouble(sStep)))), CRNumFactory.newNum(myNumClass, Double.toString(Double.parseDouble(sStep) * par)), Integer.parseInt(sNumSteps)-1));
			from = to + " ".length();
		}
		return myCRTable;
	}

	@SuppressWarnings({ "deprecation", "removal" })
	private void runClass(Class loadedClass, int [] steps) {
		java.lang.reflect.Method [] methods = loadedClass.getDeclaredMethods();
		//for(int i = 0; i < methods.length; i++) {
		//  System.out.println(methods[i]);
		//}
		java.lang.reflect.Method method = methods[0];
		Class [] parameterTypes = method.getParameterTypes();
		dimension = parameterTypes.length - 1;
		int [] ranges = new int [dimension];
		Object [] args = new Object[dimension + 1];
		for(int i = 0; i < dimension; i++) {
			ranges[i] = steps[i] + 1;
			args[i + 1] = new Integer(ranges[i]);
		}
		Object temp;
		Object result;
		try {
			temp = loadedClass.newInstance();
			result = java.lang.reflect.Array.newInstance(double.class, ranges); //is double.class supposed to be replaced with our chosen type? (double, bigint, interval)
		} catch(InstantiationException ex1) {
			System.out.println("InstantiationException");
			return ;
		} catch(IllegalAccessException ex1) {
			System.out.println("IllegalAccessException");
			return ;
		}
		args[0] = result;
		//printText("Invoking " + method + "!\n", "bold");
		long lTime ;
		try {
			lTime = -System.currentTimeMillis();
			method.invoke(temp, args);
			lTime += System.currentTimeMillis();
		} catch(IllegalAccessException ex2) {
			System.out.println("IllegalAccessException2");
			return ;
		} catch(IllegalArgumentException ex2) {
			System.out.println("IllegalArgumentException2");
			return ;
		} catch(InvocationTargetException ex2) {
			System.out.println("InvocationTargetException2");
			return ;
		}
		Object subarray = result;
		
		//updated: we need to return the multi-dimensional array of rSize (calculated above)
		//getStuffFromArray(subarray);
		//res = listTemp.stream().mapToDouble(d -> d).toArray();		
		
		//updated 2: we return the multidimensial array by overloading by dimension
		//we have nested for-loops that correspond to number of dimensions
		crCompByte.EvalCRLoop(subarray, dimension, errReduction,errDifference);
		if(!errReduction) {
			switch(dimension) {
			case 1:
				resd1 = crCompByte.d1Result ;
				break ;
			case 2:
				resd2 = crCompByte.d2Result ;
				break ;
			case 3:
				resd3 = crCompByte.d3Result ;
				break ;
			case 4:
				resd4 = crCompByte.d4Result ;
				break ;
			case 5:
				resd5 = crCompByte.d5Result ;
				break ;
			case 6:
				resd6 = crCompByte.d6Result ;
				break ;
			}			
		}
		else {
			switch(dimension) {
			case 2:
				resd1 = crCompByte.d1Result ;
				break ;
			case 4:
				resd2 = crCompByte.d2Result ;
				break ;
			case 6:
				resd3 = crCompByte.d3Result ;
				break ;
			}
		}

	
//		for(int i = 0; i < dimension ; i++) {
//			subarray = java.lang.reflect.Array.get(subarray, steps[i]);	
//		}	
		//System.out.println("Last Element = " + Double.toString(java.lang.reflect.Array.getDouble(subarray, steps[steps.length - 1])) + "\n");
		//printText("Last Element = " + Double.toString(java.lang.reflect.Array.getDouble(subarray, steps[steps.length - 1])) + "\n", "bold");

		
		//NEW: Create new double array, add each element of result to it, and return the double array
		//currently, this only returns one dimension of the output.
//		res = new double[steps[steps.length-1]+1];
//		for(int i = 0 ; i <= steps[steps.length-1];i++) {
//			res[i] = java.lang.reflect.Array.getDouble(subarray,i);
//		}
		etime = String.valueOf(lTime)+ " ms" ;
		return ;
	}
	
	private void reduceErrorsSubstitution(){
		//this function goes through the expression, substituting the old variables for new linear functions.
		
		//current issues:
		//for a variable x (0,0.01,100) we calculate 101 values (0 to 100 inclusive).
		//you can't reproduce 101 by multiplying 2 numbers together
		
		//first we go through the var List, and do the calculations to substitute out the variable for a linear function c*i + j
		int currentVar = 97 ; //starting at 'a' in ascii, tracks which variable we are at
		String newVar = "" ;
		String expression = this.exp ;
		//we need to remove all letters from this temp expression (i.e all cos, sin, tan, exp, pow calls);
		//the map is so we can put them back afterwards. Rare unused chars are used to ensure they are unique.
		//refer here to the corresponding symbol to math function mapping
		Map<Character,String> functionsToASCII = new HashMap<Character,String>();
		functionsToASCII.put('&', "sin"); functionsToASCII.put('>', "cos");functionsToASCII.put('#', "tan");functionsToASCII.put('@', "exp");
		functionsToASCII.put('<', "mod"); functionsToASCII.put(':', "cot"); functionsToASCII.put('?', "pow");
		expression = expression.replaceAll("sin","&").replaceAll("cos",">").replaceAll("tan","#").replaceAll("exp","@").replaceAll("mod","<");
		expression = expression.replaceAll("cot",":").replaceAll("pow","?");
		String variables = this.var ;
		int from = 0;
		int to = from;
		Map<Character,String> varToLinearFunction = new HashMap<Character,String>();
		
		//defining error differences array as size of dimensionality
		int counter = 0 ;
		
		while(from < variables.length()) {
			to = variables.indexOf(" ", from);
			if(to == -1) {
				to = variables.length();
			}
			String curr = variables.substring(from, to);

			if(curr.indexOf(",", 0) < 0) break;
			int index = 0;
			String sVar = curr.substring(0, curr.indexOf(",", index));
			index += sVar.length() + ",".length();
			String sFrom = curr.substring(index, curr.indexOf(",", index));
			index += sFrom.length() + ",".length();
			String sStep = curr.substring(index, curr.indexOf(",", index));
			index += sStep.length() + ",".length();
			String sNumSteps = curr.substring(index);

			from = to + " ".length();
			
			//after parsing one variable, we generate 2 new variables with their own sFrom, sStep, and sNumSteps and add them to the newVar list string
			//we also generate the linear function, and map it to the original variable so we can add it to the expression later. 
			
			//find the sNumSteps of each. sNumSteps(x) must = sNumSteps(i)*sNumSteps(j)
			int aNumSteps ;
			int bNumSteps ;
			
			//new else statement: take square root, round up to nearest integer, trim the end of the second variable
			aNumSteps = (int)Math.ceil(Math.sqrt(Integer.parseInt(sNumSteps)));
			if(Integer.parseInt(sNumSteps)%aNumSteps==0){
				bNumSteps = (int)(Integer.parseInt(sNumSteps)/aNumSteps);
				errDifference[counter] = 0 ;
				//System.out.println("0");
			}
			else {
				if(aNumSteps*(aNumSteps-1) > Integer.parseInt(sNumSteps)) {
					bNumSteps = aNumSteps - 1 ;
					if(this.lang!="byte") {
						aNumSteps = bNumSteps ;
					}
				}
				else {	
					bNumSteps = aNumSteps ;
					if(this.lang!="byte") {
						aNumSteps -= 1 ;		
					}
				}
				if(this.lang!="byte"){
					errDifference[counter] = Integer.parseInt(sNumSteps) - bNumSteps*aNumSteps ;
				}
				else {
					errDifference[counter] = Integer.parseInt(sNumSteps) - bNumSteps*(aNumSteps-1) ;
				}
			}
			//build the var for the 2 new variables
			if(type!="bigint") {
				String aVar = (char)currentVar + "," + "0" + "," + sStep + "," + (aNumSteps) ;
				String bVar = (char)(currentVar+1) + "," + (Double.parseDouble(sFrom)) + "," + sStep + "," + (bNumSteps) ;
				newVar = newVar + aVar + " " + bVar + " " ;				
			}
			else { //for bigint type, need to ensure all variables are integers
				String aVar = (char)currentVar + "," + "0" + "," + sStep + "," + (aNumSteps) ;
				String bVar = (char)(currentVar+1) + "," + (Integer.parseInt(sFrom)) + "," + sStep + "," + (bNumSteps) ;
				newVar = newVar + aVar + " " + bVar + " " ;					
			}
			
			//build the linear functions, map them to the original var.
			varToLinearFunction.put(sVar.charAt(0),"(" + bNumSteps + "*" + (char)currentVar + "+" + (char)(currentVar+1) + ")");
			currentVar += 2 ;
			counter += 1 ;
		}
		
		//set the varList to the new one we just constructed
		this.var = newVar.substring(0, newVar.length()-1) ;
		
		//now we go through the expression, substituting each variable for its mapped linear expression
		String newExp = "" ;
		char[] chars = expression.toCharArray();
		for(char c: chars){
			if(Character.isLetter(c)){
				newExp += varToLinearFunction.get(c);
			}
			else if(functionsToASCII.get(c) != null) {
				newExp += functionsToASCII.get(c) ;
			}
			else {
				newExp += Character.toString(c) ;
			}
		}
		
		this.exp = newExp ;
		//System.out.println(this.exp);
		//System.out.println(this.var);
		//System.out.println(errDifference[0]);
		//System.out.println(errDifference[1]);
		return ;
		
	}
	
//	void getStuffFromArray(Object obj) {
//		// assuming we already know obj.getClass().isArray() == true
//	    Class<?> componentType = obj.getClass().getComponentType();
//	    int size = Array.getLength(obj);
//	    for (int i = 0; i < size; i++) {
//	        Object value = Array.get(obj, i);
//	        if (value.getClass().isArray()) {
//	            getStuffFromArray(value);
//	        } else {
//	            listTemp.add((Double)value);
//	        }
//	    }
//	}
	
	/**
	 * Calculates the values from the expression using regular arithmetic, one at a time
	 * This is the base speed of computing all desired values for the given base speed.
	 * Use to compare speed of MCR engine against normal computation 
	 * Error reduction is not implemented for normal expression computation
	 * @return the output for the last computed value. Can be used to verify correctness. 
	 */
	public String runNormalExpression(){
		if(this.type=="interval"){
			return runNormalExpressionInterval();
		}
		return runNormalExpressionDouble();
	}
	
	
	private String runNormalExpressionDouble(){
		//expression that is calculated normally should not use error reduction
	    mParser myParser;
	    if(this.errReduction) {
	    	originalExp = originalExp.replaceAll("cot", "1/tan"); //given parser doesn't know cot()...
	    }
	    else {
	    	exp = exp.replaceAll("cot", "1/tan"); //given parser doesn't know cot()...      	
	    }
	    CRTable myCRTable = getVariableTableNExp();
	    myParser = new mParser(myNumClass, myCRTable.size());   //create a parser with n variables
	    for(int i = 0; i < myCRTable.size(); i++) myParser.defineVariable(i + 1, myCRTable.get(i).getName()); //define the name of each variable
	    if(this.errReduction) {
	    	myParser.define(originalExp);
	    }
	    else {
		    myParser.define(exp);	    	
	    }
	    long lParserTime = -System.currentTimeMillis();
	    myParser.parse();                           //parse the expression
	    lParserTime += System.currentTimeMillis();
	    
	    //now we need to evaluate the expression for the given range:
	    long lEvalTime = -System.currentTimeMillis();
	    CRNum result = ZERO ;
	    int numVars = myCRTable.size();     //# of variables
	    int [] counts = new int[numVars];   //this array holds the counts
	    CRNum [] vars = new CRNum[numVars]; //and here we store the current varible values
	    //System.out.println("size: " + myCRTable.size());
	    for(int i = 0; i < myCRTable.size(); i++)  {  //filling the two arrays
	      myParser.setVariable(i + 1, myCRTable.get(i).getStart());
	      counts[i] = myCRTable.get(i).getStepsNumber();
	      //System.out.println("counts " + i + ": " + counts[i]);
	      vars[i] = myCRTable.get(i).getStart();
	    }
	    
	    int currVar = myCRTable.size() - 1; //start from the inner cycle
	    while(true) {
	      counts[currVar]--;
	      if(counts[currVar]!=-1){
	    	  vars[currVar] = vars[currVar].add(myCRTable.get(currVar).getStep());  //change current var
	      }
	      myParser.setVariable(currVar + 1, vars[currVar]);

	      if(currVar == numVars - 1) {                        //if inner cycle, eval
	        result = myParser.evaluate();
	      }
	      
	      if(counts[currVar] <= 0) {                          //if cycle is done,
	        counts[currVar] = myCRTable.get(currVar).getStepsNumber();  //reset the counter
	        vars[currVar] = myCRTable.get(currVar).getStart();          //and the variable
	        currVar--;                                        //jump to the next cycle
	        if(currVar == -1) {                               //if we're done, exit
	          result = myParser.evaluate();
	          break;
	        }
	      }
	      else if(currVar < numVars - 1) {  //if we are not in the inner cycle
	        currVar = numVars - 1;            //jump there
	      }
	    }
	    lEvalTime += System.currentTimeMillis();
	    this.btime = "" + lParserTime ;
	    this.etime = "" + lEvalTime ;
	    this.crOp.rVarTable = getVariableTable(); //this resets the var table so the same MCR object can be called using CR functionality
	    return result.toString() ;

	}

	private String runNormalExpressionInterval(){
		mParser myParser;
		if(this.errReduction) {
			originalExp = originalExp.replaceAll("cot", "1/tan"); //given parser doesn't know cot()...
		}
		else {
			exp = exp.replaceAll("cot", "1/tan"); //given parser doesn't know cot()...      	
		}
		CRTable myCRTable = getVariableTableNExp();	  
		myParser = new mParser(myNumClass, myCRTable.size());   //create a parser with n variables
		for(int i = 0; i < myCRTable.size(); i++) myParser.defineVariable(i + 1, myCRTable.get(i).getName()); //define the name of each variable
		if(this.errReduction) {
			myParser.define(originalExp);
		}
		else {
			myParser.define(exp);
		}
		long lParserTime = -System.currentTimeMillis();
		myParser.parse();                           //parse the expression
		lParserTime += System.currentTimeMillis();

		//now we need to evaluate the expression for the given range:
		long lEvalTime = -System.currentTimeMillis();
		CRNum result = ZERO ;
		int numVars = myCRTable.size();     //# of variables
		int [] counts = new int[numVars];   //this array holds the counts
		CRNum [] vars = new CRNum[numVars]; //and here we store the current varible values
		for(int i = 0; i < myCRTable.size(); i++)  {  //filling the two arrays
			myParser.setVariable(i + 1, myCRTable.get(i).getStart());
			counts[i] = myCRTable.get(i).getStepsNumber();
			vars[i] = myCRTable.get(i).getStart();
		}
		int currVar = myCRTable.size() - 1; //start from the inner cycle

		while(true) {
			counts[currVar]--;
			//System.out.println(counts[currVar]);
			
			if(counts[currVar]!=-1){
				vars[currVar] = vars[currVar].add(myCRTable.get(currVar).getStep());  //change current var
			}
			
			myParser.setVariable(currVar + 1, vars[currVar]);

			if(currVar == numVars - 1) {                        //if inner cycle, eval
				//System.out.println("true");
				result = myParser.evaluate();
				//System.out.println("inner: "  +result);
			}
			if(counts[currVar] <= 0) {              //if cycle is done,
				counts[currVar] = myCRTable.get(currVar).getStepsNumber();  //reset the counter
				vars[currVar] = myCRTable.get(currVar).getStart();          //and the variable
				currVar--;                                        //jump to the next cycle
				if(currVar == -1) {                               //if we're done, exit
					result = myParser.evaluate();
					break;
				}
			}
			else if(currVar < numVars - 1) {  //if we are not in the inner cycle
				currVar = numVars - 1;            //jump there
			}

		}
		lEvalTime += System.currentTimeMillis();
		this.btime = "" + lParserTime ;
		this.etime = "" + lEvalTime ;
		this.crOp.rVarTable = getVariableTable(); //this resets the var table so the same MCR object can be called using CR functionality
		return result.toString() ;

	}
	private CRTable getVariableTableNExp() {
		CRTable myCRTable = new CRTable();
		String variables ;
		if(this.errReduction) {
			variables = originalVar ;
		}
		else {
			variables  = var ;
		}
		variables = variables.replaceAll(" ", "");
		String tempVar = ""+variables.charAt(0) ;
		for(int i = 1 ; i < variables.length() ; i++) {
			if(Character.isLetter(variables.charAt(i))){
				tempVar = tempVar + " " ;
			}
			tempVar += variables.charAt(i);
		}
		variables = tempVar ;
		
		int from = 0;
		int to = from;
		while(from < variables.length()) {
			to = variables.indexOf(" ", from);
			if(to == -1) {
				to = variables.length();
			}
			String curr = variables.substring(from, to);

			if(curr.indexOf(",", 0) < 0) break;
			int index = 0;
			String sVar = curr.substring(0, curr.indexOf(",", index));
			index += sVar.length() + ",".length();
			String sFrom = curr.substring(index, curr.indexOf(",", index));
			index += sFrom.length() + ",".length();
			String sStep = curr.substring(index, curr.indexOf(",", index));
			index += sStep.length() + ",".length();
			String sNumSteps = curr.substring(index);

			myCRTable.put(new CRVariable(myNumClass, sVar, CRNumFactory.newNum(myNumClass, sFrom), CRNumFactory.newNum(myNumClass, sStep), Integer.parseInt(sNumSteps)-1));

			from = to + " ".length();
		}
		return myCRTable;
	}

}
