package mcrcompiler;

/**
 * <p>Title: MCR Compiler</p>
 * <p>Description: Multidimensional Chains of Recurrency Compiler</p>
 * <p>Copyright: Copyright (c) 2003 University of Waterloo</p>
 * <p>Company: University of Waterloo</p>
 * @author Eugene Zima, Alexei Karpenko
 * @version 1.0
 */

import java.util.ArrayList;
import java.util.Vector;

public class CRCompiler {
	private static int MAX_DIV = 100, MAX_DSP48ES = 864, PARALLEL_FACTOR = 1;
	ArrayList<Integer> numAdds = new ArrayList<Integer>();
	ArrayList<String[]> adds = new ArrayList<String[]>(), subs = new ArrayList<String[]>(), mults = new ArrayList<String[]>(), trigs = new ArrayList<String[]>();
	ArrayList<String[]> tAdds, tSubs, tMults, tTrigs;
  String sExpression;
  CRObject rCR;
  CRObject [] aCR;
  CRTable rVarTable;
  Parser rParser;
  CRNum dResult[];
  int iResIndex;
  String realTime;
  String sBuildTime;

  String [] Value_arr;
  String [] E_arr;
  String [] I_arr;
  String [] resultVars;
  String msg, msgMid = "result", var_def = "";
  int CRexAs = 0, CRexDs = 0, CRexMs = 0, CRexSs = 0, suf, n = 0, z = 1, divFactor = 0, numTrigsNeeded, numAddersUsed, numMultsUsed, numTrigsUsed, numDividers = 0, numVars = 0, numAddVars = 0, numMulVars = 0, numSubs = 0, consts = 0, totalAdders = 0, totalMults = 0, totalSubs = 0;

  Vector myConstants;
  Class myNumClass;

  public CRCompiler(Class numClass) {
    myNumClass = numClass;
    sExpression = null;
    rCR = null;
    rVarTable = null;
    rParser = null;
  }

  public CRCompiler(Class numClass, String _sExpression, CRTable _rTable, Parser _rParser) {
    this(numClass);
    setExpression(_sExpression);
    setTable(_rTable);
    rParser = _rParser;
  }

  String getResRepresent() {
    if(rCR == null) {
      System.out.println("no CR");
      return null;
    }
    return rCR.toString();
  }

  CRNum[] getEvalRes() {
    return dResult;
  }

  String getEvalTime() {
    return realTime;
  }

  String getBuildTime() {
    return sBuildTime;
  }

  boolean buildCR() {
    long lTime;

    rCR = null;
    if(sExpression == null) {
      return false;
    }
    if(!isTableSet()) {
      return false;
    }

    rParser.setCRTable(rVarTable);
    rParser.setExpression(sExpression);
    lTime = -System.currentTimeMillis();
	rCR = rParser.execute();
    lTime += System.currentTimeMillis();

    if(rCR == null) {
      System.out.println("CR not built");
      return false;
    }

    sBuildTime = String.valueOf(lTime) + " ms";

    System.gc();

    return rCR != null;
  }
  
  boolean buildCRVHDL(int parallel) { 
	    long lTime; 
	 
	    if(sExpression == null) { 
	      return false; 
	    } 
	    if(!isTableSet()) { 
	      return false; 
	    }

	    rParser.setCRTable(rVarTable); 
	    rParser.setExpression(sExpression); 
	    lTime = -System.currentTimeMillis(); 
	    aCR = rParser.executeVHDL(parallel); 
	    lTime += System.currentTimeMillis(); 
	 
	    if(aCR.length < 1) { 
	      System.out.println("CR not built"); 
	      return false; 
	    } 
	 
	    sBuildTime = String.valueOf(lTime) + " ms"; 
	 
	   //System.gc(); 
	    return aCR.length > 0; 
	  } 

  void setParser(Parser _rParser) {
    rParser = _rParser;
  }

  void setTable(CRTable _rTable) {
    rVarTable = _rTable;
  }

  void setExpression(String _sExpression) {
    sExpression = _sExpression;
  }

  boolean isCRBuild() {
    return rCR != null;
  }

  boolean isTableSet() {
    return rVarTable != null;
  }

  private String getConstants() {
    String result = "";
    for(int i = 0; i < myConstants.size(); i++) {
      result += "CRNum const_" + Integer.toString(i) + " = CRNumFactory.newNum(" + myNumClass.getName() + ".class, \"" + (String) myConstants.get(i) + "\");\n";
    }
    return result;
  }

  private String getConstantsDoubleVersion() {
	    String result = "";
	    for(int i = 0; i < myConstants.size(); i++) {
	      result += "double const_" + Integer.toString(i) + " = " + (String) myConstants.get(i) + ";\n" ;
	    }
	    return result;
	  }

  public String compile() {
	resultVars = new String[PARALLEL_FACTOR];
    Value_arr = new String [rVarTable.size() + 1];
    E_arr = new String [rVarTable.size()];
    suf = 0;
    var_def = "";

    for(int i = 0; i < Value_arr.length; i++) Value_arr[i] = "";
    for(int i = 0; i < E_arr.length; i++) E_arr[i] = "";


    //for(int i = 0; i < rCR.getOperands().length; i++) {
      //System.out.println("Step1: " + prepar("aa", 0, rCR.getOperand(i)));
    //}
    myConstants = new Vector();
    String result_var = prepar("cc", 0, rCR);
    /*
    System.out.println("Value_arr:");
    for(int i = 0; i < Value_arr.length; i++) {
      System.out.println("(" + Value_arr[i] + ")");
    }

    System.out.println("E_arr:");
    for(int i = 0; i < E_arr.length; i++) {
      System.out.println("(" + E_arr[i] + ")");
    }

    System.out.println("--------------------------------------");
    System.out.println("=============== CODE: ================");
    System.out.println("--------------------------------------");
     */
    String func_header = "public static void prpr(CRNum ";
    for(int i = 0; i < rVarTable.size(); i++) func_header += "[]";
    func_header += " result";
    String result_str = "result";

    for(int i = rVarTable.size() - 1; i >= 0; i--) {
      String suffix = Integer.toString(rVarTable.size() - 1 - i);
      result_str += "[_cc" + suffix + "]";
      func_header += ", int nn" + suffix;
    }

    String code = result_str + " = " + result_var + "; \n";
    for(int i = 0; i < rVarTable.size(); i++) {
      String suffix = Integer.toString(rVarTable.size() - 1 - i);
      code = "for(int _cc" + suffix + " = 0; _cc" + suffix + " < nn" + suffix + "; _cc" + suffix + "++) {\n"
          + Value_arr[rVarTable.size() - i] + code + E_arr[rVarTable.size() - 1 - i] + "}\n";
      //((i - 1 >= 0)? Value_arr[i] : "")
    }
    code = Value_arr[0] + code;
    func_header += ") {\n";
    code = func_header + var_def + getConstants() + code + "}\n";

    //System.out.println(code);

    //return compileCR(rCR, 0);
    return code;
  }

  private String prepar(String l_prefix, int suf1, CRObject cCR) {
    int mv = cCR.getVarIndex();
    if(cCR instanceof CRNumber)  {
      myConstants.add(cCR.toString());
      return "const_" + Integer.toString(myConstants.size()-1);
    }

    if(cCR instanceof CRPureSum || cCR instanceof CRPureProd) {
      String [] varlist = new String[cCR.getLength()];
      for(int i = 0; i < varlist.length; i++) {
        varlist[i] = l_prefix + Integer.toString(suf + i);
        var_def += "CRNum " + varlist[i] + "; \n";
      }
      suf += cCR.getLength();

      String [] Valseq = new String[cCR.getLength()];
      String Val = new String();
      for(int i = 0; i < Valseq.length; i++) {
        Valseq[i] = varlist[i] + " = " + prepar(l_prefix, suf, cCR.getOperand(i));
        Val += Valseq[i] + "; \n";
      }

      String [] Eseq = new String[cCR.getLength() - 1];
      String E = new String();
      for(int i = 0; i < Eseq.length; i++) {
        Eseq[i] = varlist[i] + " = " + varlist[i] + (cCR instanceof CRPureSum ? ".add(" : ".multiply(") + varlist[i + 1] + ")";
        E += Eseq[i] + "; \n";
      }

      //Value_arr[mv - 1] += "\n" + Val;
      Value_arr[mv] += Val;
      E_arr[mv] += E;
      return varlist[0];
    }

    if(cCR instanceof CRTrig) {
      String [][] varlist = new String[2][cCR.getLength() / 2];
      for(int i = 0; i < 2; i++) {
        for(int j = 0; j < cCR.getLength() / 2; j++) {
          varlist[i][j] = l_prefix + Integer.toString(suf + i * cCR.getLength() / 2 + j);
          var_def += "CRNum " + varlist[i][j] + "; \n";
        }
      }
      suf += cCR.getLength() + 1;
      int worksuf = suf - 1;

      String [][] Valseq = new String[2][cCR.getLength() / 2];
      String Val = new String();
      for(int i = 0; i < 2; i++) {
        for(int j = 0; j < cCR.getLength() / 2; j++) {
          Valseq[i][j] = varlist[i][j] + " = " + prepar(l_prefix, suf, cCR.getOperand(i * cCR.getLength() / 2 + j));
          Val += Valseq[i][j] + "; \n";
        }
      }

      String [][] Eseq = new String[3][cCR.getLength() / 2 - 1];
      String E = new String();
      String workvar = l_prefix + Integer.toString(worksuf);
      var_def += "CRNum " + workvar + "; \n";
      for(int i = 0; i < cCR.getLength() / 2 - 1 ; i++) {
        Eseq[0][i] = workvar + " = " + varlist[0][i] + ".multiply(" + varlist[1][i + 1] + ").add(" + varlist[1][i] + ".multiply(" + varlist[0][i + 1] + "))";
        Eseq[1][i] = varlist[1][i] + " = " + varlist[1][i] + ".multiply(" + varlist[1][i + 1] + ").subtract(" + varlist[0][i] + ".multiply(" + varlist[0][i + 1] + "))";
        Eseq[2][i] = varlist[0][i] + " = " + workvar;
        E += Eseq[0][i] + "; \n";
        E += Eseq[1][i] + "; \n";
        E += Eseq[2][i] + "; \n";
      }
      Value_arr[mv] += Val;
      E_arr[mv] += E;
      switch(((CRTrig) cCR).type) {
        case CRTrig.Sin: return varlist[0][0];
        case CRTrig.Cos: return varlist[1][0];
        case CRTrig.Tg: return varlist[0][0] + ".divide(" + varlist[1][0] + ")";
        case CRTrig.Ctg: return varlist[1][0] + ".divide(" + varlist[0][0] + ")";
        default: return "\nUnknown Trig\n";
      }
    }


    if(cCR instanceof CREx) {
      String varlist = l_prefix + Integer.toString(suf);
      String Valseq = "";
      var_def += "CRNum " + varlist + "; \n";
      suf++;
      if(((CREx) cCR).iOpType >= CRObject.Addition && ((CREx) cCR).iOpType <= CRObject.Division) {
        String[] ar = new String[cCR.getOperands().length];
        String operation = "\nWrong Operator " + Integer.toString(((CREx) cCR).iOpType) + "\n";
        switch(((CREx) cCR).iOpType) {
          case CRObject.Addition: operation = ".add("; break;
          case CRObject.Multiplication: operation = ".multiply("; break;
          case CRObject.Division: operation = ".divide("; break;
          case CRObject.Subtraction: operation = ".subtract("; break;
        }
        String brackets = "";
        for(int i = 0; i < cCR.getOperands().length; i++) {
          ar[i] = prepar(l_prefix, suf, cCR.getOperand(i));
        }
        Valseq = varlist + " = ";
        for(int i = 0; i < ar.length; i++) {
          Valseq += ar[i] + ((i < ar.length - 1) ? operation : brackets);
          brackets += ")";
        }
      } else {
        String operation = "\nWrong Operation " + Integer.toString(((CREx) cCR).iOpType) + "\n";
        String result_var = prepar(l_prefix, suf, cCR.getOperand(0));
        switch(((CREx) cCR).iOpType) {
          case CRObject.Sin: operation = result_var + ".sin()"; break;
          case CRObject.Cos: operation = result_var + ".cos()"; break;
          case CRObject.Tg: operation =  result_var + ".tan()"; break;
          case CRObject.Ctg: operation = result_var + ".ctg()"; break;
          case CRObject.Power: operation = result_var + ".pow(" + prepar(l_prefix, suf, cCR.getOperand(1)) + ")"; break;
          case CRObject.Ln: operation =  result_var + ".log()"; break;
          case CRObject.Exp: operation = result_var + ".exp()"; break;
        }
        Valseq = varlist + " = " + operation;
      }
      Value_arr[mv + 1] += Valseq + "; \n";
      return varlist;
    }


    return "\nError\n";
    //return "new CRNum(\"" + cCR.toString() + "\")";
  }

 //modified version of code creation. Try to use primitive double types for speed purposes
  public String compileDoubleVersion() {
	resultVars = new String[PARALLEL_FACTOR];
    Value_arr = new String [rVarTable.size() + 1];
    E_arr = new String [rVarTable.size()];
    suf = 0;
    var_def = "";

    for(int i = 0; i < Value_arr.length; i++) Value_arr[i] = "";
    for(int i = 0; i < E_arr.length; i++) E_arr[i] = "";


    //for(int i = 0; i < rCR.getOperands().length; i++) {
      //System.out.println("Step1: " + prepar("aa", 0, rCR.getOperand(i)));
    //}

    myConstants = new Vector();
    String result_var = preparDoubleVersion("cc", 0, rCR);
    /*
    System.out.println("Value_arr:");
    for(int i = 0; i < Value_arr.length; i++) {
      System.out.println("(" + Value_arr[i] + ")");
    }

    System.out.println("E_arr:");
    for(int i = 0; i < E_arr.length; i++) {
      System.out.println("(" + E_arr[i] + ")");
    }

    System.out.println("--------------------------------------");
    System.out.println("=============== CODE: ================");
    System.out.println("--------------------------------------");
     */
    String func_header = "public static void prpr(double ";
    for(int i = 0; i < rVarTable.size(); i++) func_header += "[]";
    func_header += " result";
    String result_str = "result";

    for(int i = rVarTable.size() - 1; i >= 0; i--) {
      String suffix = Integer.toString(rVarTable.size() - 1 - i);
      result_str += "[_cc" + suffix + "]";
      func_header += ", int nn" + suffix;
    }

    String code = result_str + " = " + result_var + "; \n";
    for(int i = 0; i < rVarTable.size(); i++) {
      String suffix = Integer.toString(rVarTable.size() - 1 - i);
      code = "for(int _cc" + suffix + " = 0; _cc" + suffix + " < nn" + suffix + "; _cc" + suffix + "++) {\n"
          + Value_arr[rVarTable.size() - i] + code + E_arr[rVarTable.size() - 1 - i] + "}\n";
      //((i - 1 >= 0)? Value_arr[i] : "")
    }
    code = Value_arr[0] + code;
    func_header += ") {\n";
    code = func_header + var_def + getConstantsDoubleVersion() + code + "}\n";

    //System.out.println(code);

    //return compileCR(rCR, 0);
    return code;
  }

  private String preparDoubleVersion(String l_prefix, int suf1, CRObject cCR) {
    int mv = cCR.getVarIndex();
    if(cCR instanceof CRNumber)  {
      myConstants.add(cCR.toString());
      return "const_" + Integer.toString(myConstants.size()-1);
    }

    if(cCR instanceof CRPureSum || cCR instanceof CRPureProd) {
      String [] varlist = new String[cCR.getLength()];
      for(int i = 0; i < varlist.length; i++) {
        varlist[i] = l_prefix + Integer.toString(suf + i);
        var_def += "double " + varlist[i] + "; \n";
        
      }
      suf += cCR.getLength();

      String [] Valseq = new String[cCR.getLength()];
      String Val = new String();
      for(int i = 0; i < Valseq.length; i++) {
        Valseq[i] = varlist[i] + " = " + preparDoubleVersion(l_prefix, suf, cCR.getOperand(i));
        Val += Valseq[i] + "; \n";
      }

      String [] Eseq = new String[cCR.getLength() - 1];
      String E = new String();
      for(int i = 0; i < Eseq.length; i++) {
    	//primitive double addition/mul instead of wrapper object addition/mul
    	Eseq[i] = varlist[i] + " = " + varlist[i] + (cCR instanceof CRPureSum ? " + " : " * ") + varlist[i + 1] ;
        //Eseq[i] = varlist[i] + " = " + varlist[i] + (cCR instanceof CRPureSum ? ".add(" : ".multiply(") + varlist[i + 1] + ")";
        E += Eseq[i] + "; \n";
      }

      //Value_arr[mv - 1] += "\n" + Val;
      Value_arr[mv] += Val;
      E_arr[mv] += E;

      return varlist[0];
    }
    if(cCR instanceof CRTrig) {
      String [][] varlist = new String[2][cCR.getLength() / 2];
      for(int i = 0; i < 2; i++) {
        for(int j = 0; j < cCR.getLength() / 2; j++) {
          varlist[i][j] = l_prefix + Integer.toString(suf + i * cCR.getLength() / 2 + j);
          var_def += "double " + varlist[i][j] + "; \n";
        }
      }
      suf += cCR.getLength() + 1;
      int worksuf = suf - 1;

      String [][] Valseq = new String[2][cCR.getLength() / 2];
      String Val = new String();
      for(int i = 0; i < 2; i++) {
        for(int j = 0; j < cCR.getLength() / 2; j++) {
          Valseq[i][j] = varlist[i][j] + " = " + preparDoubleVersion(l_prefix, suf, cCR.getOperand(i * cCR.getLength() / 2 + j));
          Val += Valseq[i][j] + "; \n";
        }
      }

      String [][] Eseq = new String[3][cCR.getLength() / 2 - 1];
      String E = new String();
      String workvar = l_prefix + Integer.toString(worksuf);
      var_def += "double " + workvar + "; \n";
      for(int i = 0; i < cCR.getLength() / 2 - 1 ; i++) {
    	//primitive double addition/mul instead of wrapper object addition/mul
        Eseq[0][i] = workvar + " = " + varlist[0][i] + " * " + varlist[1][i + 1] + " + " + varlist[1][i] + " * " + varlist[0][i + 1];
        Eseq[1][i] = varlist[1][i] + " = " + varlist[1][i] + " * " + varlist[1][i + 1] + " - " + varlist[0][i] + " * " + varlist[0][i + 1];   	  
    	
        //old version
        //Eseq[0][i] = workvar + " = " + varlist[0][i] + ".multiply(" + varlist[1][i + 1] + ").add(" + varlist[1][i] + ".multiply(" + varlist[0][i + 1] + "))";
        //Eseq[1][i] = varlist[1][i] + " = " + varlist[1][i] + ".multiply(" + varlist[1][i + 1] + ").subtract(" + varlist[0][i] + ".multiply(" + varlist[0][i + 1] + "))";
        Eseq[2][i] = varlist[0][i] + " = " + workvar;
        E += Eseq[0][i] + "; \n";
        E += Eseq[1][i] + "; \n";
        E += Eseq[2][i] + "; \n";
      }
      Value_arr[mv] += Val;
      E_arr[mv] += E;
      switch(((CRTrig) cCR).type) {
        case CRTrig.Sin: return varlist[0][0];
        case CRTrig.Cos: return varlist[1][0];
        case CRTrig.Tg: return varlist[0][0] + "/" + varlist[1][0] ;
        case CRTrig.Ctg: return varlist[1][0] + "/" + varlist[0][0] ;
        default: return "\nUnknown Trig\n";
      }
    }

    if(cCR instanceof CREx) {
      String varlist = l_prefix + Integer.toString(suf);
      String Valseq = "";
      var_def += "double " + varlist + "; \n";
      suf++;
      if(((CREx) cCR).iOpType >= CRObject.Addition && ((CREx) cCR).iOpType <= CRObject.Division) {
        String[] ar = new String[cCR.getOperands().length];
        String operation = "\nWrong Operator " + Integer.toString(((CREx) cCR).iOpType) + "\n";
        switch(((CREx) cCR).iOpType) {
          case CRObject.Addition: operation = "+"; break;
          case CRObject.Multiplication: operation = "*"; break;
          case CRObject.Division: operation = "/"; break;
          case CRObject.Subtraction: operation = "-"; break;
        }
        String brackets = "";
        for(int i = 0; i < cCR.getOperands().length; i++) {
          ar[i] = preparDoubleVersion(l_prefix, suf, cCR.getOperand(i));
        }
        Valseq = varlist + " = ";
        for(int i = 0; i < ar.length; i++) {
          Valseq += ar[i] + ((i < ar.length - 1) ? operation : brackets);
          brackets += ")";
        }
      } else {
        String operation = "\nWrong Operation " + Integer.toString(((CREx) cCR).iOpType) + "\n";
        String result_var = preparDoubleVersion(l_prefix, suf, cCR.getOperand(0));
        switch(((CREx) cCR).iOpType) {
          case CRObject.Sin: operation = "Math.sin(" + result_var +")"; break;
          case CRObject.Cos: operation = "Math.cos(" + result_var +")"; break;
          case CRObject.Tg: operation =  "Math.tan(" + result_var +")"; break;
          case CRObject.Ctg: operation = "1/Math.tan(" + result_var +")"; break;
          case CRObject.Power: operation = "Math.pow(" + result_var + "," + preparDoubleVersion(l_prefix, suf, cCR.getOperand(1)) + ")"; break;
          case CRObject.Ln: operation =  "Math.log(" + result_var +")"; break;
          case CRObject.Exp: operation = "Math.exp(" + result_var +")"; break;
        }
        Valseq = varlist + " = " + operation;
      }
      Value_arr[mv + 1] += Valseq + "; \n";
      return varlist;
    }

    return "\nError\n";
    //return "new CRNum(\"" + cCR.toString() + "\")";
  }

  void EvalCR(CRObject cCR, int _iVarIndex) {
    CRObject rWork = cCR.Copy();
    CRNum dTemp;
    if(_iVarIndex == rVarTable.size() - 1) {
      int iSteps = rVarTable.get(_iVarIndex).getStepsNumber();

      for(int i = 0; i <= iSteps; i++) {
        dTemp = rWork.ValueOf();
        dResult[iResIndex++] = dTemp;
        rWork.Shift(_iVarIndex);
      }

    } else {
      int iSteps = rVarTable.get(_iVarIndex).getStepsNumber();

      for(int i = 0; i <= iSteps; i++) {
        //dTemp = rWork.ValueOf();    // is this needed?? (Alexei)
        EvalCR(rWork, 1 + _iVarIndex);
        rWork.Shift(_iVarIndex);
      }
    }
  }

  private String getConstantsVHDl() { 
    String result = ""; 
    for(int i = 0; i < myConstants.size(); i++) {   
        double d = Double.parseDouble((String) myConstants.get(i)); 
        String s; 
        if (d == 0.0) 
            s = "0000000000000000"; 
        else 
            s = Long.toHexString(Double.doubleToLongBits(d)); 
        result += "a(" + Integer.toString(i) + ") <= X\"" + s + "\"; -- " + d + "\n"; 
        //System.out.println("a(" + Integer.toString(i) + ") <= X\"" + s + "\"; -- " + d + "\n"); 
    } 
    return result; 
  } 
  
  public String vhdl() {
	  int topD = 0, topM = 0, topS = 0, bottomD = 0, bottomM = 0, bottomS = 0;
	  resultVars = new String[PARALLEL_FACTOR];
	numVars = rVarTable.size()/PARALLEL_FACTOR;
    Value_arr = new String [numVars + 1];
    E_arr = new String [numVars];
    I_arr = new String [numVars];
    suf = 0;

    for(int i = 0; i < Value_arr.length; i++) Value_arr[i] = "";
    for(int i = 0; i < E_arr.length; i++) E_arr[i] = "";
    for(int i = 0; i < I_arr.length; i++) I_arr[i] = "";

    
    myConstants = new Vector();
    for (int i = 0; i < PARALLEL_FACTOR; i++) {
    	getConsts(aCR[i]);
    	resultVars[i] =  preparVHDL("phi(", 0, aCR[i]);
    }
    
    for (int i = 1; i <= MAX_DIV; i++) {
    	if ((((adds.size() + CRexAs + CRexSs) * 3) + trigs.size() + ((mults.size() + (trigs.size() * 2 / 3)) * 10) * PARALLEL_FACTOR) < MAX_DSP48ES) {
    		divFactor = i;
    		break;
    	}
    }
    divFactor = 1;
    /* 
    System.out.println("Value_arr:");
    for(int i = 0; i < Value_arr.length; i++) {
      System.out.println("(" + Value_arr[i] + ")");
    }

    System.out.println("E_arr:");
    for(int i = 0; i < E_arr.length; i++) {
      System.out.println("(" + E_arr[i] + ")");
    }

    System.out.println("--------------------------------------");
    System.out.println("=============== CODE: ================");
    System.out.println("--------------------------------------");
     */
    String func_header = "library IEEE; \n" +
    					 "use IEEE.STD_LOGIC_1164.ALL;\n" +
    					 "use IEEE.STD_LOGIC_ARITH.ALL;\n\n" +
    					 "entity mcr is\n" +
    					 "Port( result : out std_logic_vector(63 downto 0);\n" +
    					 "valid  : out std_logic := '0';\n" +
    					 "clock  : in std_logic);\n" +
    					 "end mcr;\n\n" +
    					 "architecture Behavioral of mcr is\n";
    if (numVars == 1) {
    	func_header +=  "constant c0 : natural := " + (rVarTable.get(0).getStepsNumber() / PARALLEL_FACTOR) + ";\n";        
    } else {
        for (int i = 0; i < numVars; i++)
        	func_header +=  "constant c" + i + " : natural := " + ((rVarTable.get(i*PARALLEL_FACTOR).getStepsNumber() / PARALLEL_FACTOR) + 1) + ";\n";
    }
    
    func_header +=	"constant n : natural := " + (n-1);
    func_header += ";\nsubtype word is std_logic_vector(63 downto 0);\n" +
    		"type varType is array(natural range <>) of word;\n\n" +
    		"------------------------------------------------------------------------\n" +
    		"-- Component Declarations\n" +
    		"------------------------------------------------------------------------\n\n" +
    		"COMPONENT adder IS\n" +
    		"port (\n" +
    		"a: IN std_logic_VECTOR(63 downto 0);\n" +
    		"b: IN std_logic_VECTOR(63 downto 0);\n" +
    		"result: OUT std_logic_VECTOR(63 downto 0));\n" +
    		"END COMPONENT adder;\n\n" +
    		"COMPONENT subtractor IS\n" +
    		"port (\n" +
    		"a: IN std_logic_VECTOR(63 downto 0);\n" +
    		"b: IN std_logic_VECTOR(63 downto 0);\n" +
    		"result: OUT std_logic_VECTOR(63 downto 0));\n" +
    		"END COMPONENT subtractor;\n\n" +
    		"COMPONENT multiplier IS\n" +
    		"port (\n" +
    		"a: IN std_logic_VECTOR(63 downto 0);\n" +
    		"b: IN std_logic_VECTOR(63 downto 0);\n" +
    		"result: OUT std_logic_VECTOR(63 downto 0));\n" +
    		"END COMPONENT multiplier;\n\n" +
    		"COMPONENT divider IS\n" +
    		"port (\n" +
    		"a: IN std_logic_VECTOR(63 downto 0);\n" +
    		"b: IN std_logic_VECTOR(63 downto 0);\n" +
    		"result: OUT std_logic_VECTOR(63 downto 0));\n" +
    		"END COMPONENT divider;\n\n" +
    		"\n------------------------------------------------------------------------\n" +
    		"-- Signal Declarations\n" +
    		"------------------------------------------------------------------------\n\n" +
    		"signal phi : varType(0 to n);\n" +
    		"signal divide : natural := 0;\n" +
    		"signal trig : natural := 0;\n" +
    		"signal a : varType(0 to n);\n";
    
    String topStub = "if count0 = 0 then\n" + Value_arr[0] + "count0 <= 1;\n", topTemp0 = "", topTemp1 = "";
    String midStub = "", midTemp;

    for(int i = 0; i < numVars; i++) {
    	if (i > 0) {
	    	topStub += "elsif count0 <= c0 ";
	    	for (int j = 1; j < i; j++)
	    		topStub += "and count" + j + " <= c" + j + " ";
	    	topStub += "and count" + i + " = 0 then\n" + Value_arr[i] + "count" + i + " <= 1;\n";
    	}
    	midTemp = "elsif count0 <= c0 ";
    	for (int j = 1; j < numVars-i; j++) {
    		//System.out.println("j: " + j + "\nnumVars: " + numVars + "\nj == numVars: " + (j == numVars-1));
    		if (j == numVars-1)
    			midTemp += "and count" + j + " < c" + j + " ";
    		else
    			midTemp += "and count" + j + " <= c" + j + " ";
    	}
    	
    	if (i > 0) {
    		if (i == 1)
    			midTemp += "and count" + (numVars-i) + " >= c" + (numVars-i) + " ";
    		else
    			midTemp += "and count" + (numVars-i) + " > c" + (numVars-i) + " ";
    	}
    	
    	boolean foundFirst = false;
    	int numAddersNeeded;
    	tAdds = new ArrayList<String[]>();
    	for (int j = 0; j < adds.size(); j++) {
    		if (Integer.parseInt(adds.get(j)[3]) == (numVars-1 - i))
    			tAdds.add(adds.get(j));
    	}
    	numAddersNeeded = tAdds.size();

    	foundFirst = false;
    	int numMultsNeeded;
    	tMults = new ArrayList<String[]>();
    	for (int j = 0; j < mults.size(); j++) {
    		if (Integer.parseInt(mults.get(j)[3]) == (numVars-1 - i))
    			tMults.add(mults.get(j));
    	}
    	numMultsNeeded = tMults.size();
    	
    	foundFirst = false;
    	tTrigs = new ArrayList<String[]>();
    	for (int j = 0; j < trigs.size(); j++) {
    		if (Integer.parseInt(trigs.get(j)[4]) == (numVars-1 - i))
    			tTrigs.add(trigs.get(j));
    	}
    	numTrigsNeeded = tTrigs.size();
    	
    	if (numAddersNeeded == 0) numAddersUsed = 0;
    	else if (numAddersNeeded/divFactor < 1) numAddersUsed = 1;
    	else numAddersUsed = numAddersNeeded/divFactor;
    	
    	if (numMultsNeeded == 0) numMultsUsed = 0;
    	else if (numMultsNeeded/divFactor < 1) numMultsUsed = 1;
    	else numMultsUsed = numMultsNeeded/divFactor;
    	
    	if (numTrigsNeeded == 0) numTrigsUsed = 0;
    	else if (numTrigsNeeded/divFactor < 1) numTrigsUsed = 1;
    	else numTrigsUsed = numTrigsNeeded/divFactor;
    	
    	int kA = 0, kM = 0, kT = 0, lA = 0, lM = 0, lT = 0;
		if (divFactor == 1) {
	    	midStub += midTemp + "and divide = 1 then\n";
	    	for (kA = 0; kA < numAddersUsed; kA++)
	        	midStub += tAdds.get(lA++)[2] + ") <= addout(" + (totalAdders + kA) + ");\n";
	    	for (kM = 0; kM < numMultsUsed; kM++)
	        	midStub += tMults.get(lM++)[2] + ") <= multout(" + (totalMults + kM) + ");\n";
    		for (kT = 0; kT < numTrigsUsed; kT++) {
        		midStub += tTrigs.get(lT)[0]  + ") <= addout(" + (totalAdders + numAddersUsed + kT) + ");\n";
        		midStub += tTrigs.get(lT++)[2] + ") <= subout(" + (totalSubs + kT) + ");\n";
    		}
			midStub += "divide <= 0;\n";
		} else {
			int max = Math.max(((numAddersNeeded > 0) ? numAddersNeeded/numAddersUsed + ((numAddersNeeded%numAddersUsed == 0) ? 0 : 1) : 0), ((numMultsNeeded > 0) ? numMultsNeeded/numMultsUsed + ((numMultsNeeded%numMultsUsed == 0) ? 0 : 1) : 0));
			max = Math.max(max, ((numTrigsNeeded > 0) ? numTrigsNeeded/numTrigsUsed + ((numTrigsNeeded%numTrigsUsed == 0) ? 0 : 1) : 0));
	    	for (int j = 0; j < max; j++) {
	    		midStub += midTemp + "and divide = " + (j + 1) + ((numTrigsNeeded > 0) ? " and trig = 0" : "") + " then\n";
	    		for (kA = 0; kA < numAddersUsed; kA++) {
		    		if ((numAddersUsed == 1 && lA == numAddersNeeded) || (numAddersUsed > 1 && lA == numAddersNeeded-1)) break;
	        		midStub += tAdds.get(lA++)[2] + ") <= addout(" + (totalAdders + kA) + ");\n";
		    		if ((numAddersUsed == 1 && lA == numAddersNeeded) || (numAddersUsed > 1 && lA >= numAddersNeeded-numAddersUsed+1)) continue;
	        		midStub += "addin(" + ((totalAdders + kA) * 2) + ") <= " + tAdds.get(numAddersUsed-1 + lA)[0] + ");\n";
	        		midStub += "addin(" + ((totalAdders + kA) * 2 + 1) + ") <= " + tAdds.get(numAddersUsed-1  + lA)[1] + ");\n";
	    		}
	    		for (kM = 0; kM < numMultsUsed; kM++) {
		    		if ((numMultsUsed == 1 && lM == numMultsNeeded) || (numMultsUsed > 1 && lM == numMultsNeeded-1)) break;
	        		midStub += tMults.get(lM++)[2] + ") <= multout(" + (totalMults + kM) + ");\n";
		    		if ((numMultsUsed == 1 && lM == numMultsNeeded) || (numMultsUsed > 1 && lM >= numMultsNeeded-numMultsUsed+1)) continue;
	        		midStub += "multin(" + ((totalMults + kM) * 2) + ") <= " + tMults.get(numMultsUsed-1 + lM)[0] + ");\n";
	        		midStub += "multin(" + ((totalMults + kM) * 2 + 1) + ") <= " + tMults.get(numMultsUsed-1  + lM)[1] + ");\n";
	    		}
	    		int templT = lT;
	    		for (kT = 0; kT < numTrigsUsed; kT++) {
		    		if ((numTrigsUsed == 1 && lT == numTrigsNeeded) || (numTrigsUsed > 1 && lT == numTrigsNeeded-1)) break;
	        		midStub += tTrigs.get(lT)[0]  + ") <= addout(" + (totalAdders + numAddersUsed + kT) + ");\n";
	        		midStub += tTrigs.get(lT++)[2] + ") <= subout(" + (totalSubs + kT) + ");\n";
		    		if ((numTrigsUsed == 1 && lT == numTrigsNeeded) || (numTrigsUsed > 1 && lT >= numTrigsNeeded-numTrigsUsed+1)) continue;
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4)) * 2) + ") <= " + tTrigs.get(numTrigsUsed-1 + lT)[0] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4)) * 2 + 1) + ") <= " + tTrigs.get(numTrigsUsed-1  + lT)[3] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 1) * 2) + ") <= " + tTrigs.get(numTrigsUsed-1 + lT)[2] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 1) * 2 + 1) + ") <= " + tTrigs.get(numTrigsUsed-1  + lT)[1] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 2) * 2) + ") <= " + tTrigs.get(numTrigsUsed-1 + lT)[2] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 2) * 2 + 1) + ") <= " + tTrigs.get(numTrigsUsed-1  + lT)[3] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 3) * 2) + ") <= " + tTrigs.get(numTrigsUsed-1 + lT)[0] + ");\n";
	        		midStub += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 3) * 2 + 1) + ") <= " + tTrigs.get(numTrigsUsed-1  + lT)[1] + ");\n";
	    		}	
	    		lT = templT;

	    		if (j < max-1 && numTrigsNeeded > 0)
	    			midStub += "trig <= 1;\n" + midTemp + "and divide = " + (j + 1) + " and trig = 1 then\n";
	    		for (kT = 0; kT < numTrigsUsed; kT++) {
		    		if ((numTrigsUsed == 1 && lT == numTrigsNeeded) || (numTrigsUsed > 1 && lT == numTrigsNeeded-1)) break;
		    		lT++;
		    		if ((numTrigsUsed == 1 && lT == numTrigsNeeded) || (numTrigsUsed > 1 && lT >= numTrigsNeeded-numTrigsUsed+1)) continue;
	        		midStub += "addin(" + ((totalAdders + kT) * 2) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4)) + ");\n";
	        		midStub += "addin(" + ((totalAdders + kT) * 2 + 1) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 1) + ");\n";
	        		midStub += "subin(" + ((totalSubs + kT) * 2) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 2) + ");\n";
	        		midStub += "subin(" + ((totalSubs + kT) * 2 + 1) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 3) + ");\n";
	    		}
	    		
	    		if ((numAddersNeeded > 1 && j < max - 1 && ((numAddersUsed == 1  && lA < numAddersNeeded) || (numAddersUsed > 1 && ((numAddersNeeded%numAddersUsed != 0 && lA < numAddersNeeded) || (numAddersNeeded%numAddersUsed == 0 && lA < numAddersNeeded-1))))) || (numMultsNeeded > 1 && j < max - 1 && ((numMultsUsed == 1  && lA < numMultsNeeded) || (numMultsUsed > 1 && ((numMultsNeeded%numMultsUsed != 0 && lA < numMultsNeeded) || (numMultsNeeded%numMultsUsed == 0 && lA < numMultsNeeded-1))))) || (numTrigsNeeded > 1 && j < max - 1 && ((numTrigsUsed == 1  && lA < numTrigsNeeded) || (numTrigsUsed > 1 && ((numTrigsNeeded%numTrigsUsed != 0 && lA < numTrigsNeeded) || (numTrigsNeeded%numTrigsUsed == 0 && lA < numTrigsNeeded-1))))))
	    			midStub += "divide <= divide + 1;\n" + ((numTrigsNeeded > 0 && j < max - 1) ? "trig <= 0;\n" : "");
	    	}
    		if (numAddersUsed > 1)
    			midStub += tAdds.get(numAddersNeeded-1)[2] + ") <= addout(" + (totalAdders + kA) + ");\n";
    		if (numMultsUsed > 1)
    			midStub += tMults.get(numMultsNeeded-1)[2] + ") <= multout(" + (totalMults + kM) + ");\n";
    		if (numTrigsUsed > 1) {
        		midStub += tTrigs.get(numTrigsNeeded-1)[0]  + ") <= addout(" + (totalAdders + numAddersUsed + kT) + ");\n";
        		midStub += tTrigs.get(numTrigsNeeded-1)[2] + ") <= subout(" + (totalSubs + kT) + ");\n";
    		}
			midStub += "divide <= 0;\n";
		}
		for (kA = 0; kA < numAddersUsed; kA++) {
			topTemp0 += "addin(" + ((totalAdders + kA) * 2) + ") <= " + tAdds.get(kA)[0] + ");\n";
			topTemp0 += "addin(" + ((totalAdders + kA) * 2 + 1) + ") <= " + tAdds.get(kA)[1] + ");\n";
		}
		for (kM = 0; kM < numMultsUsed; kM++) {
			topTemp0 += "multin(" + ((totalMults + kM) * 2) + ") <= " + tMults.get(kM)[0] + ");\n";
			topTemp0 += "multin(" + ((totalMults + kM) * 2 + 1) + ") <= " + tMults.get(kM)[1] + ");\n";
		}
		for (kT = 0; kT < numTrigsUsed; kT++) {
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4)) * 2) + ") <= " + tTrigs.get(kT)[0] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4)) * 2 + 1) + ") <= " + tTrigs.get(kT)[3] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 1) * 2) + ") <= " + tTrigs.get(kT)[2] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 1) * 2 + 1) + ") <= " + tTrigs.get(kT)[1] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 2) * 2) + ") <= " + tTrigs.get(kT)[2] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 2) * 2 + 1) + ") <= " + tTrigs.get(kT)[3] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 3) * 2) + ") <= " + tTrigs.get(kT)[0] + ");\n";
			topTemp0 += "multin(" + ((totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 3) * 2 + 1) + ") <= " + tTrigs.get(kT)[1] + ");\n";
		}
		for (kT = 0; kT < numTrigsUsed; kT++) {
			topTemp1 += "addin(" + ((totalAdders +  kT) * 2) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4)) + ");\n";
			topTemp1 += "addin(" + ((totalAdders +  kT) * 2 + 1) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 1) + ");\n";
			topTemp1 += "subin(" + ((totalSubs +  kT) * 2) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 2) + ");\n";
			topTemp1 += "subin(" + ((totalSubs +  kT) * 2 + 1) + ") <= " + "multout(" + (totalMults + numMultsUsed - ((numMultsUsed > 1) ? 1 : 0) + (kT*4) + 3) + ");\n";
		}	
	    midStub += "count" + (numVars-i-1) + " <= count" + (numVars-i-1) + " + 1;\n";
	    for (int j = numVars-i; j < numVars; j++)
    		midStub += "count" + j + " <= 0;\n";
		totalAdders += numAddersUsed + numTrigsUsed;
		totalMults += numMultsUsed + (4*numTrigsUsed);
		totalSubs += numTrigsUsed;
    }
	if (numTrigsNeeded > 0) {
		topTemp0 += "trig <= 1;\nelsif count0 <= c0 and divide = 0 and trig = 1 then\n";
		topTemp1 += "trig <= 0;\n";
	}

	topStub += "elsif count0 <= c0 and divide = 0" + ((numTrigsNeeded > 0) ? " and trig = 0" : "") + " then\n";
	topTemp0 += "divide <= 1;\n";
	
	if (totalAdders > 0)
		func_header += "signal addin : varType(0 to " + (totalAdders*2-1) + ");\n" + 
					   "signal addout : varType(0 to " + (totalAdders-1) + ");\n";
	if (totalSubs > 0)
		func_header += "signal subin : varType(0 to " + (totalSubs*2-1) + ");\n" + 
			   	 	   "signal subout : varType(0 to " + (totalSubs-1) + ");\n";
	if (totalMults > 0)
		func_header += "signal multin : varType(0 to " + (totalMults*2-1) + ");\n" + 
					   "signal multout : varType(0 to " + (totalMults-1) + ");\n";
	if (numDividers > 0)
		func_header += "signal divin : varType(0 to " + (CRexDs*2-1) + ");\n" + 
					   "signal divout : varType(0 to " + (CRexDs-1) + ");\n";
	for(int i = 0; i < numVars; i++)
		func_header += "signal count" + i + " : natural := 0;\n";

	func_header += "\nbegin\n" +
				   "------------------------------------------------------------------------\n" +
				   "-- IMPLEMENTATION\n" +
				   "------------------------------------------------------------------------";

    func_header += "\n";
    String code = func_header + getConstantsVHDl() + "\n";
    for (int i = 0; i < totalAdders; i++)
    	code += "add" + (i + CRexAs) + ": " + "adder" + " \n" +
  		"port map (\n" +
  		"a => addin("  + (i * 2) + "),\n" +
  		"b => addin("   + (i * 2 + 1) + "),\n" +
  		"result => addout(" + i + ")\n);\n";
    for (int i = 0; i < totalMults; i++)
    	code += "mult" + (i + CRexMs) + ": " + "multiplier" + " \n" +
  		"port map (\n" +
  		"a => multin("  + (i * 2) + "),\n" +
  		"b => multin("   + (i * 2 + 1) + "),\n" +
  		"result => multout(" + i + ")\n);\n";
    for (int i = 0; i < totalSubs; i++)
    	code += "sub" + (i + CRexSs) + ": " + "subtractor" + " \n" +
  		"port map (\n" +
  		"a => subin("  + (i * 2) + "),\n" +
  		"b => subin("   + (i * 2 + 1) + "),\n" +
  		"result => subout(" + i + ")\n);\n";
    for (int i = 0; i < I_arr.length; i++)
    	code += I_arr[i];
    code += "result <= " + resultVars[rVarTable.get(0).getStepsNumber()%PARALLEL_FACTOR] + ");\n\nprocess(clock)\nbegin\nif clock'event and clock = '1' then\n" + topStub + topTemp0 + topTemp1 + midStub + "else\nvalid <= '1';\nend if;\nend if;\nend process;\nend Behavioral;\n";
    return code;
  }

  private String preparVHDL(String l_prefix, int suf1, CRObject cCR) { 
	    int mv = cCR.getVarIndex();
	    if(cCR instanceof CRNumber)  {
	      return "a(" + Integer.toString(consts++);
	    }
	    n += cCR.getLength();
	    if (cCR instanceof CRPureSum) {
	    	numAddVars++;
		      String [] varlist = new String[cCR.getLength()];
		      for(int i = 0; i < varlist.length; i++) {
		        varlist[i] = l_prefix + Integer.toString(suf + i);
		      }
		      suf += cCR.getLength();

		      String [] Valseq = new String[cCR.getLength()];
		      String Val = new String();
		      for(int i = 0; i < Valseq.length; i++) {
		        Valseq[i] = varlist[i] + ") <= " + preparVHDL(l_prefix, suf, cCR.getOperand(i)) + ")";
		        Val += Valseq[i] + "; \n";
		      }

		      String [] Iseq = new String[cCR.getLength() - 1];
		      String I = new String();
		      for(int i = 0; i < Iseq.length; i++) {
		    	  String [] add = {varlist[i], varlist[i+1], varlist[i], Integer.toString(mv)};
		    	  adds.add(add);
		      }

		      String [] Eseq = new String[cCR.getLength() - 1];
		      String E = new String();
		      for(int i = 0; i < Eseq.length; i++) {
		        Eseq[i] = varlist[i] + ") <= new_" + varlist[i] + ")";
		        E += Eseq[i] + "; \n";
		      }

		      Value_arr[mv] += Val;
		      I_arr[mv] += I;
		      E_arr[mv] += E;
		      return varlist[0];
	    	
	    }
	    if(cCR instanceof CRPureProd) {
	    	numMulVars++;
	      String [] varlist = new String[cCR.getLength()];
	      for(int i = 0; i < varlist.length; i++) {
	        varlist[i] = l_prefix + Integer.toString(suf + i);
	      }
	      suf += cCR.getLength();

	      String [] Valseq = new String[cCR.getLength()];
	      String Val = new String();
	      for(int i = 0; i < Valseq.length; i++) {
	        Valseq[i] = varlist[i] + ") <= " + preparVHDL(l_prefix, suf, cCR.getOperand(i)) + ")";
	        Val += Valseq[i] + "; \n";
	      }

	      String [] Iseq = new String[cCR.getLength() - 1];
	      String I = new String();
	      for(int i = 0; i < cCR.getLength() - 1; i++) {
	    	  String [] mult = {varlist[i], varlist[i+1], varlist[i], Integer.toString(mv)};
	    	  mults.add(mult);
	      }

	      String [] Eseq = new String[cCR.getLength() - 1];
	      String E = new String();
	      for(int i = 0; i < Eseq.length; i++) {
	        Eseq[i] = varlist[i] + ") <= new_" + varlist[i] + ")";
	        E += Eseq[i] + "; \n";
	      }

	      Value_arr[mv] += Val;
	      I_arr[mv] += I;
	      E_arr[mv] += E;
	      return varlist[0];
	    }

	    if(cCR instanceof CRTrig) {
	    	int len = cCR.getLength()/2;
	    	
	        String [][] varlist = new String[2][len];
	        for(int i = 0; i < 2; i++) {
	            for(int j = 0; j < len; j++) {
	              varlist[i][j] = l_prefix + Integer.toString(suf + i * len + j);
	            }
	          }
	        suf += cCR.getLength();

	      String [][] Valseq = new String[2][len];
	      String Val = new String();
	      for(int i = 0; i < 2; i++) {
	        for(int j = 0; j < len; j++) {
	          Valseq[i][j] = varlist[i][j] + ") <= " + preparVHDL(l_prefix, suf, cCR.getOperand(i * len + j)) + ")";
	          Val += Valseq[i][j] + "; \n";
	        }
	      }

	      String [][] Iseq = new String[2][n - 1];
	      String I = new String();
	      for(int i = 0; i < len - 1 ; i++) {
	    	  String [] trig = {varlist[0][i], varlist[0][i+1], varlist[1][i], varlist[1][i+1], Integer.toString(mv)};
	    	  trigs.add(trig);
	      }

	      String [][] Eseq = new String[2][n - 1];
	      String E = new String();
	      for(int i = 0; i < len - 1 ; i++) {
	        Eseq[0][i] = varlist[0][i] + ") <= new_" + varlist[0][i] + ")";
	        Eseq[1][i] = varlist[1][i] + ") <= new_" + varlist[1][i] + ")";
	        E += Eseq[0][i] + "; \n";
	        E += Eseq[1][i] + "; \n";
	      
	      }
	      Value_arr[mv] += Val;
	      E_arr[mv] += E;
	      I_arr[mv] += I;
	      String varStr = l_prefix + Integer.toString(suf);
	      switch(((CRTrig) cCR).type) {
	        case CRTrig.Sin: return varlist[0][0];
	        case CRTrig.Cos: return varlist[1][0];
	        case CRTrig.Tg: 
	        	I_arr[mv] += "div" + CRexDs++ + ": " + "divider" + " \n" +
		  		"port map (\n" +
		  		"a => "  + varlist[0][0] + "),\n" +
		  		"b => "   + varlist[1][0] + "),\n" +
		  		"result => " + varStr + ")\n);\n";
	        	n++; suf++;
	        	return varStr;
	        case CRTrig.Ctg: 
	        	I_arr[mv] += "div" + CRexDs++ + ": " + "divider" + " \n" +
		  		"port map (\n" +
		  		"a => "  + varlist[1][0] + "),\n" +
		  		"b => "   + varlist[0][0] + "),\n" +
		  		"result => " + varStr + ")\n);\n";
	        	n++; suf++;
	        	return varStr;
	        default: return "\nUnknown Trig\n";
	      }
	    }

	    if(cCR instanceof CREx) {
	      String varlist = l_prefix + Integer.toString(suf++);
	        String[] ar = new String[cCR.getOperands().length];
	        for(int i = 0; i < cCR.getLength(); i++) {
	          ar[i] = preparVHDL(l_prefix, suf, cCR.getOperand(i));
	        }
	      if(((CREx) cCR).iOpType >= CRObject.Addition && ((CREx) cCR).iOpType <= CRObject.Division) {
	        if (((CREx) cCR).iOpType == CRObject.Addition) {
	        	I_arr[mv] += "add" + CRexAs++ + ": " + "adder" + " \n" +
		  		"port map (\n" +
		  		"a => "  + ar[0] + "),\n" +
		  		"b => "   + ar[1] + "),\n" +
		  		"result => " + varlist + ")\n);\n";
	        } else  if (((CREx) cCR).iOpType == CRObject.Subtraction) {
	        	I_arr[mv] += "sub" + CRexSs++ + ": " + "subtractor" + " \n" +
		  		"port map (\n" +
		  		"a => "  + ar[0] + "),\n" +
		  		"b => "   + ar[1] + "),\n" +
		  		"result => " + varlist + ")\n);\n";
	        } else  if (((CREx) cCR).iOpType == CRObject.Multiplication) {
	        	I_arr[mv] += "mult" + CRexMs++ + ": " + "multiplier" + " \n" +
		  		"port map (\n" +
		  		"a => "  + ar[0] + "),\n" +
		  		"b => "   + ar[1] + "),\n" +
		  		"result => " + varlist + ")\n);\n";
	        } else  if (((CREx) cCR).iOpType == CRObject.Division) {
	        	I_arr[mv] += "div" + CRexDs++ + ": " + "divider" + " \n" +
		  		"port map (\n" +
		  		"a => "  + ar[0] + "),\n" +
		  		"b => "   + ar[1] + "),\n" +
		  		"result => " + varlist + ")\n);\n";
	        }
	      }
	      return varlist;
	    }


	    return "\nError\n";
	    //return "new CRNum(\"" + cCR.toString() + "\")";
	  }
   
  private void getConsts(CRObject cCR) { 
      if(cCR instanceof CRNumber) 
        myConstants.add(cCR.toString()); 
       
      if (cCR instanceof CRPureSum || cCR instanceof CRPureProd || cCR instanceof CREx) { 
            for(int i = 0; i < cCR.getLength(); i++) 
                getConsts(cCR.getOperand(i)); 
      } 
       
      if(cCR instanceof CRTrig) { 
          int len = cCR.getLength()/2; 
        for(int i = 0; i < 2; i++) 
          for(int j = 0; j < len; j++) 
            getConsts(cCR.getOperand(i * len + j)); 
      } 
  }

  public void setParallel(int i) {
	  this.PARALLEL_FACTOR = i;
  }

  public int getParallel() {
	  return this.PARALLEL_FACTOR;
  } 

  public void setDSP(int i) {
	  this.MAX_DSP48ES = i;
  }

  public int getDSP() {
	  return this.MAX_DSP48ES;
  } 
}
