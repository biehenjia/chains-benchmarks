package mcrcompiler;

class CROperator {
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
  int dim ;

  CROperator() {
    sExpression = null;
    rCR = null;
    rVarTable = null;
    rParser = null;
  }

  CROperator(String _sExpression, CRTable _rTable, Parser _rParser) {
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

//  CRNum[] getEvalRes() {
//    return cr1Result;
//  }

  String getEvalTime() {
    return realTime;
  }

  String getBuildTime() {
    return sBuildTime;
  }

  boolean buildCR() {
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
	    rCR = rParser.execute(); 
	    lTime += System.currentTimeMillis(); 
	 
	    if(rCR == null) { 
	      System.out.println("CR not built"); 
	      return false; 
	    } 
	    sBuildTime = String.valueOf(lTime) + " ms"; 
	 
	   //System.gc(); 
	    dim = rVarTable.size();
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

  void evaluate(boolean errReduction,int[] errDifference) {
    long lTime;

    if(!isCRBuild()) {
      return ;
    }
    if(!isTableSet()) {
      return ;
    }
    rCR.Init();

    int iSize = rVarTable.size();
    int iArSize = 1;
    iResIndex = 0;

    for(int i = 0; i < iSize; i++) {
      CRVariable pVar = rVarTable.get(i);
      int iSteps = pVar.getStepsNumber();
      iArSize *= iSteps + 1;
    }
    lTime = -System.currentTimeMillis();
    //old call:
    //EvalCR(rCR, 0);
    //new call:
    EvalCRLoop(rCR,iSize,errReduction,errDifference);
    lTime += System.currentTimeMillis();

    realTime = "" + String.valueOf(lTime) + " ms";
    /*
      for(int i=0; i<iSize; i++) {
       CRVariable pVar = rVarTable.get(i);
       double dStep = pVar.getStep();
       int iSteps = pVar.getStepsNumber();
      }
     */
    System.gc();

    return ;
  }

  //old recursive evaluation function
  //has been replaced by loop evaluation function that uses overloading
  void EvalCR(CRObject cCR, int _iVarIndex) {
    CRObject rWork = cCR.Copy();
    CRNum dTemp;
    if(_iVarIndex == rVarTable.size() - 1) {
      int iSteps = rVarTable.get(_iVarIndex).getStepsNumber();

      for(int i = 0; i <= iSteps; i++) {
        dTemp = rWork.ValueOf();
        cr1Result[iResIndex++] = dTemp;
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
  
  void EvalCRLoop(CRObject cCR, int dimension,boolean errReduction,int[] errDifference){
	  //differentiate between reducing errors or not
	  if(errReduction) {
		  if(dimension > 6){
			  System.out.println("Error: MCR with error reduction supports max of 3 variables");			  
		  }
		  else {
			  //System.out.println(dimension);
			  switch(dimension) {
			  case 2:
				  EvalCRLoop_ol1_errorReduce(cCR,errDifference);
				  break ;
			  case 4:
				  EvalCRLoop_ol2_errorReduce(cCR,errDifference);
				  break ;
			  case 6:
				  EvalCRLoop_ol3_errorReduce(cCR,errDifference);
				  break ;
			  }			  
		  }
	  }
	  else {
		  switch(dimension) {
		  case 1:
			  EvalCRLoop_ol1(cCR);
			  break ;
		  case 2:
			  EvalCRLoop_ol2(cCR);
			  break ;
		  case 3:
			  EvalCRLoop_ol3(cCR);
			  break ;
		  case 4:
			  EvalCRLoop_ol4(cCR);
			  break ;
		  case 5:
			  EvalCRLoop_ol5(cCR);
			  break ;
		  case 6:
			  EvalCRLoop_ol6(cCR);
			  break ;
		  }
	  }
	  return ;
  }
  //non-error reducing versions
  void EvalCRLoop_ol1(CRObject cCR){
	  CRObject rWork = cCR.Copy();
	  CRNum dTemp;
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  cr1Result = new CRNum[iSteps1+1];
	  d1Result = new double[iSteps1+1];
	  for(int i1 = 0; i1 <= iSteps1; i1++){
		  dTemp = rWork.ValueOf();
		  cr1Result[i1] = dTemp;
		  d1Result[i1] = dTemp.doubleValue();
		  rWork.Shift(0);
		  
	  }
  }
  void EvalCRLoop_ol2(CRObject cCR){
	  CRNum dTemp;
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  cr2Result = new CRNum[iSteps1+1][iSteps2+1];
	  d2Result = new double[iSteps1+1][iSteps2+1];
	  for(int i1 = 0; i1 <= iSteps1; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 <= iSteps2; i2++){
			  dTemp = rWork.ValueOf();
			  cr2Result[i1][i2] = dTemp;
			  d2Result[i1][i2] = dTemp.doubleValue();
			  rWork.Shift(1);		  
		  }
		  cCR.Shift(0);
	  }
  }

  void EvalCRLoop_ol3(CRObject cCR){
	  CRNum dTemp;
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  cr3Result = new CRNum[iSteps1+1][iSteps2+1][iSteps3+1];
	  d3Result = new double[iSteps1+1][iSteps2+1][iSteps3+1];
	  for(int i1 = 0; i1 <= iSteps1; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 <= iSteps2; i2++){
			  CRObject rWork2 = rWork.Copy();
			  for(int i3 = 0; i3 <= iSteps3; i3++){
				  dTemp = rWork2.ValueOf();
				  cr3Result[i1][i2][i3] = dTemp;
				  d3Result[i1][i2][i3] = dTemp.doubleValue();
				  rWork2.Shift(2);
			  }
			  rWork.Shift(1);
		  }
		  cCR.Shift(0);
		  
	  }
  }
  
  void EvalCRLoop_ol4(CRObject cCR){
	  CRNum dTemp;
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber();
	  cr4Result = new CRNum[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1];
	  d4Result = new double[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1];
	  for(int i1 = 0; i1 <= iSteps1; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 <= iSteps2; i2++){
			  CRObject rWork2 = rWork.Copy();
			  for(int i3 = 0; i3 <= iSteps3; i3++){
				  CRObject rWork3 = rWork2.Copy();
				  for(int i4 = 0; i4 <= iSteps4; i4++){
					  dTemp = rWork3.ValueOf();
					  cr4Result[i1][i2][i3][i4] = dTemp;	
					  d4Result[i1][i2][i3][i4] = dTemp.doubleValue();
					  rWork3.Shift(3);
				  }

				  rWork2.Shift(2);
			  }
			  rWork.Shift(1);
		  }
		  cCR.Shift(0);
		  
	  }
  }

  void EvalCRLoop_ol5(CRObject cCR){
	  CRNum dTemp;
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber();
	  int iSteps5 = rVarTable.get(4).getStepsNumber();
	  cr5Result = new CRNum[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1][iSteps5+1];
	  d5Result = new double[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1][iSteps5+1];
	  for(int i1 = 0; i1 <= iSteps1; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 <= iSteps2; i2++){
			  CRObject rWork2 = rWork.Copy();
			  for(int i3 = 0; i3 <= iSteps3; i3++){
				  CRObject rWork3 = rWork2.Copy();
				  for(int i4 = 0; i4 <= iSteps4; i4++){
					  CRObject rWork4 = rWork3.Copy();
					  for(int i5 = 0; i5 <= iSteps5; i5++) {
						  dTemp = rWork4.ValueOf();
						  cr5Result[i1][i2][i3][i4][i5] = dTemp;
						  d5Result[i1][i2][i3][i4][i5] = dTemp.doubleValue();
						  rWork4.Shift(4);
					  }
					  rWork3.Shift(3);
				  }
				  rWork2.Shift(2);
			  }
			  rWork.Shift(1);
		  }
		  cCR.Shift(0);
		  
	  }
  }

  void EvalCRLoop_ol6(CRObject cCR){
	  CRNum dTemp;
	  int iSteps1 = rVarTable.get(0).getStepsNumber();
	  int iSteps2 = rVarTable.get(1).getStepsNumber();
	  int iSteps3 = rVarTable.get(2).getStepsNumber();
	  int iSteps4 = rVarTable.get(3).getStepsNumber();
	  int iSteps5 = rVarTable.get(4).getStepsNumber();
	  int iSteps6 = rVarTable.get(5).getStepsNumber();
	  cr6Result = new CRNum[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1][iSteps5+1][iSteps6+1];
	  d6Result = new double[iSteps1+1][iSteps2+1][iSteps3+1][iSteps4+1][iSteps5+1][iSteps6+1];
	  for(int i1 = 0; i1 <= iSteps1; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 <= iSteps2; i2++){
			  CRObject rWork2 = rWork.Copy();
			  for(int i3 = 0; i3 <= iSteps3; i3++){
				  CRObject rWork3 = rWork2.Copy();
				  for(int i4 = 0; i4 <= iSteps4; i4++){
					  CRObject rWork4 = rWork3.Copy();
					  for(int i5 = 0; i5 <= iSteps5; i5++) {
						  CRObject rWork5 = rWork4.Copy();
						  for(int i6 = 0 ;i6 <= iSteps6; i6++) {
							  dTemp = rWork5.ValueOf();
							  cr6Result[i1][i2][i3][i4][i5][i6] = dTemp;
							  d6Result[i1][i2][i3][i4][i5][i6] = dTemp.doubleValue();
							  rWork5.Shift(5);
						  }
						  rWork4.Shift(4);
					  }
					  rWork3.Shift(3);
				  }
				  rWork2.Shift(2);
			  }
			  rWork.Shift(1);
		  }
		  cCR.Shift(0);
		  
	  }
  }

  //error reduction versions
  void EvalCRLoop_ol1_errorReduce(CRObject cCR,int[] errDifference){
	  CRNum dTemp;
	  int iSteps1_a = rVarTable.get(0).getStepsNumber() + 1;
	  int iSteps1_b = rVarTable.get(1).getStepsNumber() + 1;
	  cr1Result = new CRNum[(iSteps1_a)*(iSteps1_b) + errDifference[0]];
	  d1Result = new double[(iSteps1_a)*(iSteps1_b) + errDifference[0]];
	  //System.out.println("dlength: " + cr1Result.length);
	  for(int i1 = 0; i1 < iSteps1_a; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 < iSteps1_b; i2++){
			  dTemp = rWork.ValueOf();
			  cr1Result[iSteps1_b*i1 + i2] = dTemp ;
			  d1Result[iSteps1_b*i1 + i2] = dTemp.doubleValue() ;
			  rWork.Shift(1);
			  //System.out.println(iSteps1_b*i1 + i2);
		  }
		  cCR.Shift(0);
	  }
	  //additional loop to fully fill result array (incase of errDifference !=0)
	  CRObject rWork = cCR.Copy();
	  for(int e1 = 0 ; e1 < errDifference[0] ; e1++){
		  dTemp = rWork.ValueOf();
		  cr1Result[iSteps1_a*iSteps1_b + e1] = dTemp ;
		  d1Result[iSteps1_a*iSteps1_b + e1] = dTemp.doubleValue() ;
		  //System.out.println(iSteps1_a*iSteps1_b + e1);
		  rWork.Shift(1);
	  }
  }

  void EvalCRLoop_ol2_errorReduce(CRObject cCR,int[] errDifference){
	  CRNum dTemp;
	  int iSteps1_a = rVarTable.get(0).getStepsNumber()+1;
	  int iSteps1_b = rVarTable.get(1).getStepsNumber()+1;
	  int iSteps2_a = rVarTable.get(2).getStepsNumber()+1;
	  int iSteps2_b = rVarTable.get(3).getStepsNumber()+1;
	  //System.out.println(iSteps1_a + ", " + iSteps1_b + ", " + iSteps2_a + ", " + iSteps2_b + ", ");
	  cr2Result = new CRNum[(iSteps1_a)*(iSteps1_b) + errDifference[0]][(iSteps2_a)*(iSteps2_b) + errDifference[1]];
	  d2Result = new double[(iSteps1_a)*(iSteps1_b) + errDifference[0]][(iSteps2_a)*(iSteps2_b) + errDifference[1]];
	  for(int i1 = 0; i1 < iSteps1_a; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 < iSteps1_b; i2++){
			  CRObject rWork2 = rWork.Copy();
			  for(int i3 = 0; i3 < iSteps2_a; i3++){
				  CRObject rWork3 = rWork2.Copy();
				  for(int i4 = 0; i4 < iSteps2_b; i4++){
					  dTemp = rWork3.ValueOf();
					  cr2Result[iSteps1_b*i1 + i2][iSteps2_b*i3 + i4] = dTemp ;	
					  d2Result[iSteps1_b*i1 + i2][iSteps2_b*i3 + i4] = dTemp.doubleValue() ;
					  rWork3.Shift(3);
				  }

				  rWork2.Shift(2);
			  }
			  //additional loop to fill inner array (incase of errDifference[1]!=0)
			  CRObject rWork3 = rWork2.Copy();
			  for(int e2 = 0 ; e2 < errDifference[1] ; e2++){
				  dTemp = rWork3.ValueOf();
				  cr2Result[iSteps1_b*i1 + i2][iSteps2_a*iSteps2_b + e2] = dTemp ;
				  d2Result[iSteps1_b*i1 + i2][iSteps2_a*iSteps2_b + e2] = dTemp.doubleValue() ;
				  //System.out.println(iSteps1_a*iSteps1_b + e1);
				  rWork3.Shift(3);
			  }
			  //end of additional loop
			  rWork.Shift(1);
		  }
		  cCR.Shift(0);
		  
	  }
	  //additional loop to fully fill result array (incase of errDifference[0] !=0)
	  CRObject rWork = cCR.Copy();
	  for(int e1 = 0 ; e1 < errDifference[0] ; e1++){
		  CRObject rWork2 = rWork.Copy();
		  for(int i3 = 0; i3 < iSteps2_a; i3++){
			  CRObject rWork3 = rWork2.Copy();
			  for(int i4 = 0; i4 < iSteps2_b; i4++){
				  dTemp = rWork3.ValueOf();
				  cr2Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*i3 + i4] = dTemp ;	
				  d2Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*i3 + i4] = dTemp.doubleValue() ;	
				  rWork3.Shift(3);
			  }

			  rWork2.Shift(2);
		  }
		  //additional loop to fill inner array (incase of errDifference[1]!=0)
		  CRObject rWork3 = rWork2.Copy();
		  for(int e2 = 0 ; e2 < errDifference[1] ; e2++){
			  dTemp = rWork3.ValueOf();
			  cr2Result[iSteps1_b*iSteps1_a + e1][iSteps2_a*iSteps2_b + e2] = dTemp ;
			  d2Result[iSteps1_b*iSteps1_a + e1][iSteps2_a*iSteps2_b + e2] = dTemp.doubleValue() ;
			  //System.out.println(iSteps1_a*iSteps1_b + e1);
			  rWork3.Shift(3);
		  }
		  //end of additional loop
		  rWork.Shift(1);

	  }

  }

  void EvalCRLoop_ol3_errorReduce(CRObject cCR,int[] errDifference){
	  CRNum dTemp;
	  int iSteps1_a = rVarTable.get(0).getStepsNumber()+1;
	  int iSteps1_b = rVarTable.get(1).getStepsNumber()+1;
	  int iSteps2_a = rVarTable.get(2).getStepsNumber()+1;
	  int iSteps2_b = rVarTable.get(3).getStepsNumber()+1;
	  int iSteps3_a = rVarTable.get(4).getStepsNumber()+1;
	  int iSteps3_b = rVarTable.get(5).getStepsNumber()+1;
	  cr3Result = new CRNum[(iSteps1_a)*(iSteps1_b) + errDifference[0]][(iSteps2_a)*(iSteps2_b) + errDifference[1]][(iSteps3_a)*(iSteps3_b) + errDifference[2]];
	  d3Result = new double[(iSteps1_a)*(iSteps1_b) + errDifference[0]][(iSteps2_a)*(iSteps2_b) + errDifference[1]][(iSteps3_a)*(iSteps3_b) + errDifference[2]];
	  for(int i1 = 0; i1 < iSteps1_a; i1++){
		  CRObject rWork = cCR.Copy();
		  for(int i2 = 0; i2 < iSteps1_b; i2++){
			  CRObject rWork2 = rWork.Copy();
			  for(int i3 = 0; i3 < iSteps2_a; i3++){
				  CRObject rWork3 = rWork2.Copy();
				  for(int i4 = 0; i4 < iSteps2_b; i4++){
					  CRObject rWork4 = rWork3.Copy();
					  for(int i5 = 0; i5 < iSteps3_a; i5++) {
						  CRObject rWork5 = rWork4.Copy();
						  for(int i6 = 0 ;i6 < iSteps3_b; i6++) {
							  dTemp = rWork5.ValueOf();
							  cr3Result[iSteps1_b*i1 + i2][iSteps2_b*i3 + i4][iSteps3_b*i5 + i6] = dTemp;	
							  d3Result[iSteps1_b*i1 + i2][iSteps2_b*i3 + i4][iSteps3_b*i5 + i6] = dTemp.doubleValue();
							  rWork5.Shift(5);
						  }
						  rWork4.Shift(4);
					  }
					  //additional loop to fill innerMOST array (incase of errDifference[2]!=0)
					  CRObject rWork5 = rWork4.Copy();
					  for(int e3 = 0 ;e3 < errDifference[2]; e3++) {
						  dTemp = rWork5.ValueOf();
						  cr3Result[iSteps1_b*i1 + i2][iSteps2_b*i3 + i4][iSteps3_a*iSteps3_b + e3] = dTemp;
						  d3Result[iSteps1_b*i1 + i2][iSteps2_b*i3 + i4][iSteps3_a*iSteps3_b + e3] = dTemp.doubleValue();
						  rWork5.Shift(5);
					  }
					  rWork3.Shift(3);
				  }
				  rWork2.Shift(2);
			  }
			  //additional loop to fill second inner array (incase of errDifference[1]!=0)
			  CRObject rWork3 = rWork2.Copy();
			  for(int e2 = 0; e2 < errDifference[1]; e2++){
				  CRObject rWork4 = rWork3.Copy();
				  for(int i5 = 0; i5 < iSteps3_a; i5++) {
					  CRObject rWork5 = rWork4.Copy();
					  for(int i6 = 0 ;i6 < iSteps3_b; i6++) {
						  dTemp = rWork5.ValueOf();
						  cr3Result[iSteps1_b*i1 + i2][iSteps2_b*iSteps2_a + e2][iSteps3_b*i5 + i6] = dTemp;
						  d3Result[iSteps1_b*i1 + i2][iSteps2_b*iSteps2_a + e2][iSteps3_b*i5 + i6] = dTemp.doubleValue();
						  rWork5.Shift(5);
					  }
					  rWork4.Shift(4);
				  }
				  //additional loop to fill innerMOST array (incase of errDifference[2]!=0)
				  CRObject rWork5 = rWork4.Copy();
				  for(int e3 = 0 ;e3 < errDifference[2]; e3++) {
					  dTemp = rWork5.ValueOf();
					  cr3Result[iSteps1_b*i1 + i2][iSteps2_b*iSteps2_a + e2][iSteps3_a*iSteps3_b + e3] = dTemp;		
					  d3Result[iSteps1_b*i1 + i2][iSteps2_b*iSteps2_a + e2][iSteps3_a*iSteps3_b + e3] = dTemp.doubleValue();	
					  rWork5.Shift(5);
				  }
				  rWork3.Shift(3);
			  }
			  
			  rWork.Shift(1);
		  }
		  cCR.Shift(0);
		  
	  }
	  CRObject rWork = cCR.Copy();
	  for(int e1 = 0; e1 < errDifference[0]; e1++){
		  CRObject rWork2 = rWork.Copy();
		  for(int i3 = 0; i3 < iSteps2_a; i3++){
			  CRObject rWork3 = rWork2.Copy();
			  for(int i4 = 0; i4 < iSteps2_b; i4++){
				  CRObject rWork4 = rWork3.Copy();
				  for(int i5 = 0; i5 < iSteps3_a; i5++) {
					  CRObject rWork5 = rWork4.Copy();
					  for(int i6 = 0 ;i6 < iSteps3_b; i6++) {
						  dTemp = rWork5.ValueOf();
						  cr3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*i3 + i4][iSteps3_b*i5 + i6] = dTemp;	
						  d3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*i3 + i4][iSteps3_b*i5 + i6] = dTemp.doubleValue();	
						  rWork5.Shift(5);
					  }
					  rWork4.Shift(4);
				  }
				  //additional loop to fill innerMOST array (incase of errDifference[2]!=0)
				  CRObject rWork5 = rWork4.Copy();
				  for(int e3 = 0 ;e3 < errDifference[2]; e3++) {
					  dTemp = rWork5.ValueOf();
					  cr3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*i3 + i4][iSteps3_a*iSteps3_b + e3] = dTemp;		
					  d3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*i3 + i4][iSteps3_a*iSteps3_b + e3] = dTemp.doubleValue();	
					  rWork5.Shift(5);
				  }
				  rWork3.Shift(3);
			  }
			  rWork2.Shift(2);
		  }
		  //additional loop to fill second inner array (incase of errDifference[1]!=0)
		  CRObject rWork3 = rWork2.Copy();
		  for(int e2 = 0; e2 < errDifference[1]; e2++){
			  CRObject rWork4 = rWork3.Copy();
			  for(int i5 = 0; i5 < iSteps3_a; i5++) {
				  CRObject rWork5 = rWork4.Copy();
				  for(int i6 = 0 ;i6 < iSteps3_b; i6++) {
					  dTemp = rWork5.ValueOf();
					  cr3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*iSteps2_a + e2][iSteps3_b*i5 + i6] = dTemp;		
					  d3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*iSteps2_a + e2][iSteps3_b*i5 + i6] = dTemp.doubleValue();	
					  rWork5.Shift(5);
				  }
				  rWork4.Shift(4);
			  }
			  //additional loop to fill innerMOST array (incase of errDifference[2]!=0)
			  CRObject rWork5 = rWork4.Copy();
			  for(int e3 = 0 ;e3 < errDifference[2]; e3++) {
				  dTemp = rWork5.ValueOf();
				  cr3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*iSteps2_a + e2][iSteps3_a*iSteps3_b + e3] = dTemp;
				  d3Result[iSteps1_b*iSteps1_a + e1][iSteps2_b*iSteps2_a + e2][iSteps3_a*iSteps3_b + e3] = dTemp.doubleValue();
				  rWork5.Shift(5);
			  }
			  rWork3.Shift(3);
		  }
		  
		  rWork.Shift(1);
	  }

  }

}
