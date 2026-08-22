package mcrcompiler;

/**
 * <p>Title: MCR Compiler</p>
 * <p>Description: Multidimensional Chains of Recurrency Compiler</p>
 * <p>Copyright: Copyright (c) 2003 University of Waterloo</p>
 * <p>Company: University of Waterloo</p>
 * @author Eugene Zima, Alexei Karpenko
 * @version 1.0
 */

import org.apache.bcel.*;
import org.apache.bcel.generic.*;
import org.apache.bcel.Constants;
import org.apache.bcel.classfile.*;

import java.lang.reflect.Array;
import java.util.Vector;

public class CRByteCode {
  String sExpression;
  CRObject rCR;
  CRTable rVarTable;
  Parser rParser;
  //overloading for crResult - supports upto 6 variables without error reduction, or 3 variables with error reduction
  CRNum cr1Result[];
  CRNum cr2Result[][];
  CRNum cr3Result[][][];
  CRNum cr4Result[][][][];
  CRNum cr5Result[][][][][];
  CRNum cr6Result[][][][][][];

  //overloaded double class for easy access if need be
  double d1Result[];
  double d2Result[][];
  double d3Result[][][];
  double d4Result[][][][];
  double d5Result[][][][][];
  double d6Result[][][][][][];
  int iResIndex;
  String realTime;
  String sBuildTime;

  InstructionList [] Value_arr;
  InstructionList [] E_arr;
  int suf;
  String var_def = "";

  //InstructionList il;
  ConstantPoolGen constPool;
  InstructionFactory factory;
  MethodGen mg;
  Vector localVars;
  byte [] classData;
  private long compileTime = 0;
  private boolean generateClassFile = false;

  public CRByteCode() {
    sExpression = null;
    rCR = null;
    rVarTable = null;
    rParser = null;
  }

  public CRByteCode(String _sExpression, CRTable _rTable, Parser _rParser) {
    setExpression(_sExpression);
    setTable(_rTable);
    rParser = _rParser;
  }

  public void setGenerateClassFile(boolean generate) {
    generateClassFile = generate;
  }

  public long getCompileTime() {
    return compileTime;
  }

  String getResRepresent() {
    if(rCR == null) {
      System.out.println("no CR");
      return null;
    }
    return rCR.toString();
  }

//  double[] getEvalRes() {
//    return dResult;
//  }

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

  public String compile() {
    compileTime = -System.currentTimeMillis();
    localVars = new Vector();
    InstructionList il = new InstructionList();
    ClassGen cg = new ClassGen("TempByteCode", "java.lang.Object",
                               "<generated>", Constants.ACC_PUBLIC | Constants.ACC_SUPER,
                               null);
    ConstantPoolGen cp = constPool = cg.getConstantPool(); // cg creates constant pool
    //LocalVariableGen vg = new LocalVariableGen();

    Type [] argTypes = new Type[rVarTable.size() + 1];
    String [] argNames = new String[rVarTable.size() + 1];
    argTypes[0] = new ArrayType(Type.DOUBLE, rVarTable.size());
    argNames[0] = "result";
    for(int i = 1; i < rVarTable.size() + 1; i++) {
      argTypes[i] = Type.INT;
      argNames[i] = "nn" + Integer.toString(i - 1);
    }

    mg = new MethodGen(Constants.ACC_STATIC | Constants.ACC_PUBLIC, // access flags
                                  Type.VOID,         // return type
                                  argTypes,          // argument types
                                  argNames,          // arg names
                                  "prpr", "TempByteCode",    // method, class
                                  il, cp);
    factory = new InstructionFactory(cg);

    Value_arr = new InstructionList [rVarTable.size() + 1];
    //E_arr = new String [rVarTable.size() - 1];
    E_arr = new InstructionList [rVarTable.size()];
    suf = rVarTable.size() + 1;
    var_def = "";

    for(int i = 0; i < Value_arr.length; i++) Value_arr[i] = new InstructionList();
    for(int i = 0; i < E_arr.length; i++) E_arr[i] = new InstructionList();


    //for(int i = 0; i < rCR.getOperands().length; i++) {
      //System.out.println("Step1: " + prepar("aa", 0, rCR.getOperand(i)));
    //}
    int result_var = prepar("cc", 0, rCR);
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

    //for(int i = 0; i < Value_arr.length; i++) Value_arr[i].dispose();
    //for(int i = 0; i < E_arr.length; i++) E_arr[i].dispose();

    //String code = result_str + " = " + result_var + "; \n";

    LocalVariableGen [] iterators = new LocalVariableGen[rVarTable.size()];
    for(int i = 0; i < rVarTable.size(); i++) {
      LocalVariableGen lg = mg.addLocalVariable("i" + Integer.toString(suf), ObjectType.DOUBLE, null, null);
      localVars.add(lg);
      iterators[i] = lg;
    }

    InstructionList code = new InstructionList();
    code.append(new ALOAD(0));
    code.append(new ILOAD(iterators[rVarTable.size() - 1].getIndex()));
    for(int i = 1; i < rVarTable.size(); i++) {
      code.append(new AALOAD());
      code.append(new ILOAD(iterators[rVarTable.size() - 1 - i].getIndex()));
    }
    code.append(new DLOAD(result_var));
    code.append(new DASTORE());

    for(int i = 0; i < rVarTable.size(); i++) {
      int suffix = rVarTable.size() - 1 - i;
      //code = "for(int _cc" + suffix + " = 0; _cc" + suffix + " < nn" + suffix + "; _cc" + suffix + "++) {\n"
      //    + Value_arr[rVarTable.size() - i] + code + E_arr[rVarTable.size() - 1 - i] + "}\n";

      LocalVariableGen lg = iterators[i];

      InstructionList forLoop = new InstructionList();
      InstructionList afterLoop = new InstructionList();
      InstructionList body = new InstructionList();
      body.append(Value_arr[rVarTable.size() - i]);
      body.append(code);
      body.append(E_arr[rVarTable.size() - 1 - i]);


      forLoop.append(new ICONST(0));
      forLoop.append(new ISTORE(lg.getIndex()));
      afterLoop.append(new IINC(lg.getIndex(), 1));
      afterLoop.append(new ILOAD(lg.getIndex()));
      afterLoop.append(new ILOAD(suffix + 1));
      afterLoop.append(factory.createBranchInstruction(Constants.IF_ICMPLT, body.getStart()));
      forLoop.append(new GOTO(afterLoop.getInstructionHandles()[1]));
      forLoop.append(body);
      forLoop.append(afterLoop);
      code = forLoop;
      suf++;
    }
    //il.append()
    il.append(Value_arr[0]);
    il.append(code);
    il.append(new RETURN());
    il.setPositions(true);

    for(int i = 0; i < localVars.size(); i++) {
      LocalVariableGen lg = (LocalVariableGen) localVars.get(i);
      lg.setStart(il.getStart());
      lg.setEnd(il.getEnd());
    }
    mg.setMaxStack();
    cg.addMethod(mg.getMethod());
    il.dispose(); // Allow instruction handles to be reused
    cg.addEmptyConstructor(Constants.ACC_PUBLIC);

    compileTime += System.currentTimeMillis();

    if(generateClassFile) {
      String classPath = this.getClass().getProtectionDomain().getCodeSource().getLocation().toString();
      String fileName = classPath + "TempByteCode.class";
      fileName = fileName.substring(6);
      //System.out.println("Output file is " + fileName + "\n");
      try {
        cg.getJavaClass().dump(fileName);
      } catch(java.io.IOException e) {
        System.err.println(e);
      }
    }

    classData = cg.getJavaClass().getBytes();

    return getPseudoCode(cg.getMethods());
  }

  public Class loadClass() {
    MemoryClassLoader loader = new MemoryClassLoader();
    Class main = null;
    main = loader.loadClass(classData); //.newInstance();
    return main;
  }

  private int prepar(String l_prefix, int suf1, CRObject cCR) {
    int mv = cCR.getVarIndex();
    if(cCR instanceof CRNumber) {
      LocalVariableGen lg = mg.addLocalVariable("work" + Integer.toString(suf), ObjectType.DOUBLE, null, null);
      localVars.add(lg);
      Value_arr[mv + 1].append(new LDC2_W(constPool.addDouble(((CRNumber) cCR).ValueOf().doubleValue())));
      Value_arr[mv + 1].append(new DSTORE(lg.getIndex()));
      suf++;
      return lg.getIndex();
    }


    if(cCR instanceof CRPureSum || cCR instanceof CRPureProd) {
      int [] varlist = new int[cCR.getLength()];
      for(int i = 0; i < varlist.length; i++) {
        LocalVariableGen lg = mg.addLocalVariable("work" + Integer.toString(suf + i), ObjectType.DOUBLE, null, null);
        localVars.add(lg);
        varlist[i] = lg.getIndex();
        //varlist[i] = suf + i;
        //var_def += "double " + varlist[i] + "; \n";
      }
      suf += cCR.getLength();

      //String [] Valseq = new String[cCR.getLength()];
      //String Val = new String();
      for(int i = 0; i < cCR.getLength(); i++) {
        //Valseq[i] = varlist[i] + " = " + prepar(l_prefix, suf, cCR.getOperand(i));
        Value_arr[mv].append(new DLOAD(prepar(l_prefix, suf, cCR.getOperand(i))));
        Value_arr[mv].append(new DSTORE(varlist[i]));
        //Val += Valseq[i] + "; \n";
      }

      //String [] Eseq = new String[cCR.getLength() - 1];
      //String E = new String();
      for(int i = 0; i < cCR.getLength() - 1; i++) {
        //Eseq[i] = varlist[i] + " = " + varlist[i] + (cCR instanceof CRPureSum ? " + " : " * ") + varlist[i + 1];
        E_arr[mv].append(new DLOAD(varlist[i]));
        E_arr[mv].append(new DLOAD(varlist[i + 1]));
        if(cCR instanceof CRPureSum) {
           E_arr[mv].append(new DADD());
        } else {
          E_arr[mv].append(new DMUL());
        }
        E_arr[mv].append(new DSTORE(varlist[i]));
        //E += Eseq[i] + "; \n";
      }

      //Value_arr[mv - 1] += "\n" + Val;
      //Value_arr[mv] += Val;
      //E_arr[mv] += E;
      return varlist[0];
    }

    if(cCR instanceof CRTrig) {
      int [][] varlist = new int[2][cCR.getLength() / 2];
      for(int i = 0; i < 2; i++) {
        for(int j = 0; j < cCR.getLength() / 2; j++) {
          LocalVariableGen lg = mg.addLocalVariable("work" + Integer.toString(suf + i * cCR.getLength() / 2 + j), ObjectType.DOUBLE, null, null);
          localVars.add(lg);
          varlist[i][j] = lg.getIndex();
          //varlist[i][j] = suf + i * cCR.getLength() / 2 + j;
          //var_def += "double " + varlist[i][j] + "; \n";
        }
      }
      suf += cCR.getLength() + 1;
      int worksuf = suf - 1;

      ////String [][] Valseq = new String[2][cCR.getLength() / 2];
      String Val = new String();
      for(int i = 0; i < 2; i++) {
        for(int j = 0; j < cCR.getLength() / 2; j++) {
          //Valseq[i][j] = varlist[i][j] + " = " + prepar(l_prefix, suf, cCR.getOperand(i * cCR.getLength() / 2 + j));
          //Val += Valseq[i][j] + "; \n";
          Value_arr[mv].append(new DLOAD(prepar(l_prefix, suf, cCR.getOperand(i * cCR.getLength() / 2 + j))));
          Value_arr[mv].append(new DSTORE(varlist[i][j]));
        }
      }

      //String [][] Eseq = new String[3][cCR.getLength() / 2 - 1];
      //String E = new String();
      LocalVariableGen lg = mg.addLocalVariable("work" + Integer.toString(worksuf), ObjectType.DOUBLE, null, null);
      localVars.add(lg);
      int workvar = lg.getIndex();
      //var_def += "double " + workvar + "; \n";
      for(int i = 0; i < cCR.getLength() / 2 - 1 ; i++) {
        //Eseq[0][i] = workvar + " = " + varlist[0][i] + " * " + varlist[1][i + 1] + " + " + varlist[1][i] + " * " + varlist[0][i + 1];
        E_arr[mv].append(new DLOAD(varlist[0][i]));
        E_arr[mv].append(new DLOAD(varlist[1][i + 1]));
        E_arr[mv].append(new DMUL());
        E_arr[mv].append(new DLOAD(varlist[1][i]));
        E_arr[mv].append(new DLOAD(varlist[0][i + 1]));
        E_arr[mv].append(new DMUL());
        E_arr[mv].append(new DADD());
        E_arr[mv].append(new DSTORE(workvar));
        //Eseq[1][i] = varlist[1][i] + " = " + varlist[1][i] + " * " + varlist[1][i + 1] + " - " + varlist[0][i] + " * " + varlist[0][i + 1];
        E_arr[mv].append(new DLOAD(varlist[1][i]));
        E_arr[mv].append(new DLOAD(varlist[1][i + 1]));
        E_arr[mv].append(new DMUL());
        E_arr[mv].append(new DLOAD(varlist[0][i]));
        E_arr[mv].append(new DLOAD(varlist[0][i + 1]));
        E_arr[mv].append(new DMUL());
        E_arr[mv].append(new DSUB());
        E_arr[mv].append(new DSTORE(varlist[1][i]));
        //Eseq[2][i] = varlist[0][i] + " = " + workvar;
        E_arr[mv].append(new DLOAD(workvar));
        E_arr[mv].append(new DSTORE(varlist[0][i]));
        //E += Eseq[0][i] + "; \n";
        //E += Eseq[1][i] + "; \n";
        //E += Eseq[2][i] + "; \n";
      }
      //Value_arr[mv] += Val;
      //E_arr[mv] += E;
      switch(((CRTrig) cCR).type) {
        case CRTrig.Sin: return varlist[0][0];
        case CRTrig.Cos: return varlist[1][0];
        case CRTrig.Tg: //return varlist[0][0] + " / " + varlist[1][0];
          Value_arr[mv + 1].append(new DLOAD(varlist[0][0]));
          Value_arr[mv + 1].append(new DLOAD(varlist[1][0]));
          Value_arr[mv + 1].append(new DDIV());
          Value_arr[mv + 1].append(new DSTORE(workvar));
          return workvar;
        case CRTrig.Ctg: //return varlist[1][0] + " / " + varlist[0][0];
          Value_arr[mv + 1].append(new DLOAD(varlist[1][0]));
          Value_arr[mv + 1].append(new DLOAD(varlist[0][0]));
          Value_arr[mv + 1].append(new DDIV());
          Value_arr[mv + 1].append(new DSTORE(workvar));
          return workvar;
        default: return 0; //return "\nUnknown Trig\n";
      }
    }


    if(cCR instanceof CREx) {
      //String varlist = l_prefix + Integer.toString(suf);
      LocalVariableGen lg = mg.addLocalVariable("work" + Integer.toString(suf), ObjectType.DOUBLE, null, null);
      localVars.add(lg);
      int varlist = lg.getIndex();
      //String Valseq = "";
      //var_def += "double " + varlist + "; \n";
      suf++;
      if(((CREx) cCR).iOpType >= CRObject.Addition && ((CREx) cCR).iOpType <= CRObject.Division) {
        //String[] ar = new String[cCR.getOperands().length];
        //String operation = "\nWrong Operator " + Integer.toString(((CREx) cCR).iOpType) + "\n";
        int [] ar = new int[cCR.getOperands().length];
        Instruction operation = null;
        switch(((CREx) cCR).iOpType) {
          case CRObject.Addition: operation = new DADD(); break;       //operation = " + "; break;
          case CRObject.Multiplication: operation = new DMUL(); break; //operation = " * "; break;
          case CRObject.Division: operation = new DDIV(); break;      //operation = " / "; break;
          case CRObject.Subtraction: operation = new DSUB(); break;    //operation = " - "; break;
        }
        //Valseq = varlist + " = ";
        //for(int i = 0; i < ar.length; i++) {
        //  Valseq += ar[i] + ((i < ar.length - 1) ? operation : "");
        //}
        for(int i = 0; i < cCR.getOperands().length; i++) {
          ar[i] = prepar(l_prefix, suf, cCR.getOperand(i));
        }
        for(int i = 0; i < cCR.getOperands().length; i++) {
          Value_arr[mv + 1].append(new DLOAD(ar[i]));
        }
        for(int i = 0; i < cCR.getOperands().length - 1; i++) {
          Value_arr[mv + 1].append(operation.copy());
        }
        Value_arr[mv + 1].append(new DSTORE(varlist));
      } else if(((CREx) cCR).iOpType == CRObject.Ctg) {
        int result_var = prepar(l_prefix, suf, cCR.getOperand(0));
        Value_arr[mv + 1].append(new DCONST(1));
        Value_arr[mv + 1].append(new DLOAD(result_var));
        Value_arr[mv + 1].append(factory.createInvoke("java.lang.Math", "tan", Type.DOUBLE, new Type[] {Type.DOUBLE}, Constants.INVOKESTATIC));
        Value_arr[mv + 1].append(new DDIV());
        Value_arr[mv + 1].append(new DSTORE(varlist));
      } else if(((CREx) cCR).iOpType == CRObject.Power) {
        int result_var1 = prepar(l_prefix, suf, cCR.getOperand(0));
        int result_var2 = prepar(l_prefix, suf, cCR.getOperand(1));
        Value_arr[mv + 1].append(new DLOAD(result_var1));
        Value_arr[mv + 1].append(new DLOAD(result_var2));
        Value_arr[mv + 1].append(factory.createInvoke("java.lang.Math", "pow", Type.DOUBLE, new Type[] { Type.DOUBLE, Type.DOUBLE }, Constants.INVOKESTATIC));
        Value_arr[mv + 1].append(new DSTORE(varlist));
      } else {
        //System.out.println("************************ NOT IMPLEMENTED ************************");
        /*
        String operation = "\nWrong Operation " + Integer.toString(((CREx) cCR).iOpType) + "\n";
        String result_var = prepar(l_prefix, suf, cCR.getOperand(0));
        switch(((CREx) cCR).iOpType) {
          case CRObject.Sin: operation = "Math.sin(" + result_var + ")"; break;
          case CRObject.Cos: operation = "Math.cos(" + result_var + ")"; break;
          case CRObject.Tg: operation = "Math.tan(" + result_var + ")"; break;
          case CRObject.Ctg: operation = "1.0 / Math.tan(" + result_var + ")"; break;
          case CRObject.Power: operation = "Math.pow(" + result_var + ", " + prepar(l_prefix, suf, cCR.getOperand(1)) + ")"; break;
          case CRObject.Ln: operation = "Math.log(" + result_var + ")"; break;
          case CRObject.Exp: operation = "Math.exp(" + result_var + ")"; break;
        }
        Valseq = varlist + " = " + operation;
        */

       String operation = "";
       switch(((CREx) cCR).iOpType) {
         case CRObject.Sin: operation = "sin"; break;
         case CRObject.Cos: operation = "cos"; break;
         case CRObject.Tg: operation = "tan"; break;
         //case CRObject.Ctg: operation = "1.0 / Math.tan(" + result_var + ")"; break;    //HANDLED ABOVE
         //case CRObject.Power: operation = "Math.pow(" + result_var + ", " + prepar(l_prefix, suf, cCR.getOperand(1)) + ")"; break;    //HANDLED ABOVE
         case CRObject.Ln: operation = "log"; break;
         case CRObject.Exp: operation = "exp"; break;
       }
       int result_var = prepar(l_prefix, suf, cCR.getOperand(0));
       Value_arr[mv + 1].append(new DLOAD(result_var));
       Value_arr[mv + 1].append(factory.createInvoke("java.lang.Math", operation, Type.DOUBLE, new Type[] { Type.DOUBLE }, Constants.INVOKESTATIC));
       Value_arr[mv + 1].append(new DSTORE(varlist));
      }
      //Value_arr[mv + 1] += Valseq + "; \n";
      return varlist;
    }


    //return "\nError\n";
    return 0;
  }

  public String getPseudoCode(Method[] methods) {
    String result = "";
    for(int i = 0; i < methods.length; i++) {
      result += methods[i].toString() + "\n";

      Code code = methods[i].getCode();

      if(code != null) result += code + "\n";
      Constant [] constants = code.getConstantPool().getConstantPool();
      LocalVariable [] locals = code.getLocalVariableTable().getLocalVariableTable();
      result += "=== Constant Pool: ===\n" ;
      for(int j = 0; j < constants.length; j++) {
        if(constants[j] != null) result += constants[j] + "\n";
      }
      result += "\n=== Local Variable Table: ===\n";
      for(int j = 0; j < locals.length; j++) {
        if(locals[j] != null)
          result += locals[j] + "\n";
      }
      /*
      org.apache.bcel.generic.Type [] types = methods[i].getArgumentTypes();
      for(int j = 0; j < types.length; j++) {
        System.out.println(types[j].getSignature());
      }
      */
    }
    return result;
  }

//this function is never used for bytecode evaluation...
//  void EvalCR(CRObject cCR, int _iVarIndex) {
//    CRObject rWork = cCR.Copy();
//    double dTemp;
//    if(_iVarIndex == rVarTable.size() - 1) {
//      int iSteps = rVarTable.get(_iVarIndex).getStepsNumber();
//
//      for(int i = 0; i <= iSteps; i++) {
//        dTemp = rWork.ValueOf().doubleValue();
//        dResult[iResIndex++] = dTemp;
//        rWork.Shift(_iVarIndex);
//      }
//
//    } else {
//      int iSteps = rVarTable.get(_iVarIndex).getStepsNumber();
//
//      for(int i = 0; i <= iSteps; i++) {
//        //dTemp = rWork.ValueOf();    // is this needed?? (Alexei)
//        EvalCR(rWork, 1 + _iVarIndex);
//        rWork.Shift(_iVarIndex);
//      }
//    }
//  }
//  
  
  
  //overloading functions for return values
  public void EvalCRLoop(Object subarray, int dimension, boolean errReduction,int[] errDifference) {
	  long lTime = -System.currentTimeMillis();
		if(!errReduction) {
			switch(dimension) {
			case 1:
				EvalCRLoop_ol1(subarray);
				break ;
			case 2:
				EvalCRLoop_ol2(subarray);
				break ;
			case 3:
				EvalCRLoop_ol3(subarray);
				break ;				
			case 4:
				EvalCRLoop_ol4(subarray);
				break ;
			case 5:
				EvalCRLoop_ol5(subarray);
				break ;
			case 6:
				EvalCRLoop_ol6(subarray);
				break ;

			}			
		}
		else {
			switch(dimension) {
			case 2:
				EvalCRLoop_ol1_errorReduce(subarray,errDifference);
				break ;
			case 4:
				EvalCRLoop_ol2_errorReduce(subarray,errDifference);
				break ;
			case 6:
				EvalCRLoop_ol3_errorReduce(subarray,errDifference);
				break ;
			}
		}
		lTime += System.currentTimeMillis();
  }
  
  private void EvalCRLoop_ol1(Object subarray) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  d1Result = new double[iSteps1+1];
	  for(int i = 0; i <= iSteps1 ; i++){
		  d1Result[i] = (double)Array.get(subarray, i);
	  }

  }
  
  private void EvalCRLoop_ol2(Object subarray) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  d2Result = new double[iSteps1+1][iSteps2+1];
	  for(int i = 0; i <= iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 <= iSteps2 ; i2++){
			  d2Result[i][i2] = (double)Array.get(subarray1, i2);	
		  }
	  }

  }
  
  private void EvalCRLoop_ol3(Object subarray) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  d3Result = new double[iSteps1+1][iSteps2+1][iSteps3+1];
	  for(int i = 0; i <= iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 <= iSteps2 ; i2++){
			  Object subarray2 = Array.get(subarray1, i2);
			  for(int i3 = 0; i3 <= iSteps3 ; i3++){
				  d3Result[i][i2][i3] = (double)Array.get(subarray2, i3);	 
			  }			  
		  }
	  }

  }

  private void EvalCRLoop_ol4(Object subarray) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber();
	  d4Result = new double[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1];
	  for(int i = 0; i <= iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 <= iSteps2 ; i2++){
			  Object subarray2 = Array.get(subarray1, i2);
			  for(int i3 = 0; i3 <= iSteps3 ; i3++){
				  Object subarray3 = Array.get(subarray2, i3);
				  for(int i4 = 0; i4 <= iSteps4 ; i4++) {
					  d4Result[i][i2][i3][i4] = (double)Array.get(subarray3, i4);	 					  
				  }
			  }			  
		  }
	  }

  }

  private void EvalCRLoop_ol5(Object subarray) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber();
	  int iSteps5 = rVarTable.get(4).getStepsNumber();
	  d5Result = new double[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1][iSteps5+1];
	  for(int i = 0; i <= iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 <= iSteps2 ; i2++){
			  Object subarray2 = Array.get(subarray1, i2);
			  for(int i3 = 0; i3 <= iSteps3 ; i3++){
				  Object subarray3 = Array.get(subarray2, i3);
				  for(int i4 = 0; i4 <= iSteps4 ; i4++) {
					  Object subarray4 = Array.get(subarray3, i4);
					  for(int i5 = 0; i5 <= iSteps5 ; i5++) {
					  	d5Result[i][i2][i3][i4][i5] = (double)Array.get(subarray4, i5);	 
					  }
				  }
			  }			  
		  }
	  }

  }

  private void EvalCRLoop_ol6(Object subarray) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber();
	  int iSteps5 = rVarTable.get(4).getStepsNumber();
	  int iSteps6 = rVarTable.get(5).getStepsNumber();
	  d6Result = new double[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1][iSteps5+1][iSteps6+1];
	  for(int i = 0; i <= iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 <= iSteps2 ; i2++){
			  Object subarray2 = Array.get(subarray1, i2);
			  for(int i3 = 0; i3 <= iSteps3 ; i3++){
				  Object subarray3 = Array.get(subarray2, i3);
				  for(int i4 = 0; i4 <= iSteps4 ; i4++) {
					  Object subarray4 = Array.get(subarray3, i4);
					  for(int i5 = 0; i5 <= iSteps5 ; i5++) {
						  Object subarray5 = Array.get(subarray4, i5);
						  for(int i6 = 0; i6 <= iSteps6 ; i6++) {
							  d6Result[i][i2][i3][i4][i5][i6] = (double)Array.get(subarray5, i6);	
						  }
					  }
				  }
			  }			  
		  }
	  }

  }

  //error reduction versions
  private void EvalCRLoop_ol1_errorReduce(Object subarray,int[] errDifference) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber()+1;
	  int [] edSwitch = {0,0};
	  if(errDifference[0]==0) {
		  iSteps1 += 1 ;
		  edSwitch[0] = 1 ;
	  }
	  //System.out.println(iSteps2);
	  d1Result = new double[(iSteps1)*(iSteps2) + errDifference[0]];
	  for(int i = 0; i < iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 < iSteps2 ; i2++){
			  d1Result[iSteps2*i + i2] = (double)Array.get(subarray1, i2);
			  //System.out.println(iSteps2*i + i2 + " = " + d1Result[iSteps2*i + i2]);
		  }
	  }
	  //System.out.println(errDifference[0]);
	  Object subarray1 = Array.get(subarray, iSteps1 - edSwitch[0]);
	  for(int e1 = 0; e1 < errDifference[0] ; e1++){
		  d1Result[iSteps2*iSteps1 + e1] = (double)Array.get(subarray1,e1);
	  }

  }

  private void EvalCRLoop_ol2_errorReduce(Object subarray,int[] errDifference) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber()+1;
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber()+1;
	  int [] edSwitch = {0,0};
	  if(errDifference[0]==0) {
		  iSteps1 += 1 ;
		  edSwitch[0] = 1 ;
	  }
	  if(errDifference[1]==0) {
		  iSteps3 += 1 ;
		  edSwitch[1] = 1 ;
		  	  
	  }

	  //System.out.println(iSteps1 + ", " + iSteps2 + ", " + iSteps3 + ", " + iSteps4 + ", ");
	  d2Result = new double[(iSteps1)*(iSteps2) + errDifference[0]][(iSteps3)*(iSteps4) + errDifference[1]];
	  for(int i = 0; i < iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 < iSteps2 ; i2++){
			  Object subarray2 = Array.get(subarray1, i2);
			  for(int i3 = 0; i3 < iSteps3 ; i3++){
				  Object subarray3 = Array.get(subarray2, i3);
				  for(int i4 = 0; i4 < iSteps4 ; i4++) {
					  d2Result[iSteps2*i + i2][iSteps4*i3 + i4] = (double)Array.get(subarray3, i4);	 
					  //System.out.println((iSteps2*i + i2) + "," + (iSteps4*i3 + i4) + ": " +  d2Result[iSteps2*i + i2][iSteps4*i3 + i4]);
				  }
			  }
			  Object subarray3 = Array.get(subarray2, iSteps3 - edSwitch[1]);
			  for(int e2 = 0; e2 < errDifference[1] ; e2++) {
				  d2Result[iSteps2*i + i2][iSteps4*iSteps3 + e2] = (double)Array.get(subarray3, e2);	 
				  //System.out.println((iSteps2*i + i2) + "," + (iSteps4*i3 + i4) + ": " +  d2Result[iSteps2*i + i2][iSteps4*i3 + i4]);
			  }

		  }
	  }
	  Object subarray1 = Array.get(subarray, iSteps1 - edSwitch[0]);
	  for(int e1 = 0; e1 < errDifference[0] ; e1++){
		  Object subarray2 = Array.get(subarray1, e1);
		  for(int i3 = 0; i3 < iSteps3 ; i3++){
			  Object subarray3 = Array.get(subarray2, i3);
			  for(int i4 = 0; i4 < iSteps4 ; i4++) {
				  d2Result[iSteps2*iSteps1 + e1][iSteps4*i3 + i4] = (double)Array.get(subarray3, i4);	 
				  //System.out.println((iSteps2*i + i2) + "," + (iSteps4*i3 + i4) + ": " +  d2Result[iSteps2*i + i2][iSteps4*i3 + i4]);
			  }
		  }
		  Object subarray3 = Array.get(subarray2, iSteps3 - edSwitch[1]);
		  for(int e2 = 0; e2 < errDifference[1] ; e2++) {
			  d2Result[iSteps2*iSteps1 + e1][iSteps4*iSteps3 + e2] = (double)Array.get(subarray3, e2);	 
			  //System.out.println((iSteps2*i + i2) + "," + (iSteps4*i3 + i4) + ": " +  d2Result[iSteps2*i + i2][iSteps4*i3 + i4]);
		  }

	  }

  }
  
  private void EvalCRLoop_ol3_errorReduce(Object subarray,int[] errDifference) {
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber()+1;
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber()+1;
	  int iSteps5 = rVarTable.get(4).getStepsNumber();
	  int iSteps6 = rVarTable.get(5).getStepsNumber()+1;
	  int [] edSwitch = {0,0,0}; //makes sure reflection Array.get doesn't go out of bounds (circumvents using if statement to increase speed)
	  if(errDifference[0]==0) {
		  iSteps1 += 1 ;
		  edSwitch[0] = 1 ;
	  }
	  if(errDifference[1]==0) {
		  iSteps3 += 1 ;
		  edSwitch[1] = 1 ;
		  	  
	  }
	  if(errDifference[2]==0) {
		  iSteps5 += 1 ;	
		  edSwitch[2] = 1 ;
	  }
	  //System.out.println(iSteps5 + " and " + iSteps6 + " and " + errDifference[2]);
	  d3Result = new double[(iSteps1)*(iSteps2)+ errDifference[0]][(iSteps3)*(iSteps4)+ errDifference[1]][(iSteps5)*(iSteps6)+ errDifference[2]];
	  for(int i = 0; i < iSteps1 ; i++){
		  Object subarray1 = Array.get(subarray, i);
		  for(int i2 = 0; i2 < iSteps2 ; i2++){
			  Object subarray2 = Array.get(subarray1, i2);
			  for(int i3 = 0; i3 < iSteps3 ; i3++){
				  Object subarray3 = Array.get(subarray2, i3);
				  for(int i4 = 0; i4 < iSteps4 ; i4++) {
					  Object subarray4 = Array.get(subarray3, i4);
					  for(int i5 = 0; i5 < iSteps5 ; i5++) {
						  Object subarray5 = Array.get(subarray4, i5);
						  for(int i6 = 0; i6 < iSteps6 ; i6++) {
							  d3Result[iSteps2*i + i2][iSteps4*i3 + i4][iSteps6*i5 + i6] = (double)Array.get(subarray5, i6);	
						  }
					  }
					  Object subarray5 = Array.get(subarray4, iSteps5 - edSwitch[2]);
					  for(int e3 = 0; e3 < errDifference[2] ; e3++) {
						  d3Result[iSteps2*i + i2][iSteps4*i3 + i4][iSteps6*iSteps5 + e3] = (double)Array.get(subarray5, e3);	
					  }

				  }
			  }
			  Object subarray3 = Array.get(subarray2, iSteps3 - edSwitch[1]);
			  for(int e2 = 0; e2 < errDifference[1] ; e2++){
				  Object subarray4 = Array.get(subarray3, e2);
				  for(int i5 = 0; i5 < iSteps5 ; i5++) {
					  Object subarray5 = Array.get(subarray4, i5);
					  for(int i6 = 0; i6 < iSteps6 ; i6++) {
						  d3Result[iSteps2*i + i2][iSteps4*iSteps3 + e2][iSteps6*i5 + i6] = (double)Array.get(subarray5, i6);	
					  }
				  }
				  Object subarray5 = Array.get(subarray4, iSteps5 - edSwitch[2]);
				  for(int e3 = 0; e3 < errDifference[2] ; e3++) {
					  d3Result[iSteps2*i + i2][iSteps4*iSteps3 + e2][iSteps6*iSteps5 + e3] = (double)Array.get(subarray5, e3);	
				  }

			  }
		  }

	  }
	  Object subarray1 = Array.get(subarray, iSteps1 - edSwitch[0]);
	  for(int e1 = 0; e1 < errDifference[0] ; e1++){
		  Object subarray2 = Array.get(subarray1, e1);
		  for(int i3 = 0; i3 < iSteps3 ; i3++){
			  Object subarray3 = Array.get(subarray2, i3);
			  for(int i4 = 0; i4 < iSteps4 ; i4++) {
				  Object subarray4 = Array.get(subarray3, i4);
				  for(int i5 = 0; i5 < iSteps5 ; i5++) {
					  Object subarray5 = Array.get(subarray4, i5);
					  for(int i6 = 0; i6 < iSteps6 ; i6++) {
						  d3Result[iSteps2*iSteps1 + e1][iSteps4*i3 + i4][iSteps6*i5 + i6] = (double)Array.get(subarray5, i6);	
					  }
				  }
				  Object subarray5 = Array.get(subarray4, iSteps5 - edSwitch[2]);
				  for(int e3 = 0; e3 < errDifference[2] ; e3++) {
					  d3Result[iSteps2*iSteps1 + e1][iSteps4*i3 + i4][iSteps6*iSteps5 + e3] = (double)Array.get(subarray5, e3);	
				  }

			  }
		  }
		  Object subarray3 = Array.get(subarray2, iSteps3 - edSwitch[1]);
		  for(int e2 = 0; e2 < errDifference[1] ; e2++){
			  Object subarray4 = Array.get(subarray3, e2);
			  for(int i5 = 0; i5 < iSteps5 ; i5++) {
				  Object subarray5 = Array.get(subarray4, i5);
				  for(int i6 = 0; i6 < iSteps6 ; i6++) {
					  d3Result[iSteps2*iSteps1 + e1][iSteps4*iSteps3 + e2][iSteps6*i5 + i6] = (double)Array.get(subarray5, i6);	
				  }
			  }
			  Object subarray5 = Array.get(subarray4, iSteps5 - edSwitch[2]);
			  for(int e3 = 0; e3 < errDifference[2] ; e3++) {
				  d3Result[iSteps2*iSteps1 + e1][iSteps4*iSteps3 + e2][iSteps6*iSteps5 + e3] = (double)Array.get(subarray5, e3);	
			  }

		  }
	  }


  }

}
