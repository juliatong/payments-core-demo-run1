       IDENTIFICATION DIVISION.
       PROGRAM-ID. STMTGEN.
       AUTHOR. PAYMENTS-CORE.
      *----------------------------------------------------------------
      * STMTGEN - NIGHTLY STATEMENT SUMMARY
      * READS POSTED TRANSACTIONS, SORTED BY ACCOUNT, AND WRITES ONE
      * SUMMARY LINE PER ACCOUNT FOR THE STATEMENTS SERVICE.
      *
      * INPUT  DD STMTIN  - POSTED TRANSACTIONS
      * OUTPUT DD STMTOUT - ACCOUNT SUMMARIES
      *----------------------------------------------------------------
       ENVIRONMENT DIVISION.
       INPUT-OUTPUT SECTION.
       FILE-CONTROL.
           SELECT STMTIN  ASSIGN TO "STMTIN"
               ORGANIZATION IS LINE SEQUENTIAL
               FILE STATUS IS WS-IN-STATUS.
           SELECT STMTOUT ASSIGN TO "STMTOUT"
               ORGANIZATION IS LINE SEQUENTIAL
               FILE STATUS IS WS-OUT-STATUS.

       DATA DIVISION.
       FILE SECTION.
       FD  STMTIN.
       01  POSTED-TXN.
           05  PT-ACCT-ID              PIC X(10).
           05  PT-POST-DATE            PIC 9(8).
           05  PT-DR-CR                PIC X.
           05  PT-AMT                  PIC 9(11)V99.
       FD  STMTOUT.
       01  STMTOUT-REC                 PIC X(56).

       WORKING-STORAGE SECTION.
       01  WS-IN-STATUS                PIC XX.
       01  WS-OUT-STATUS               PIC XX.
       01  WS-EOF                      PIC X VALUE 'N'.
           88  END-OF-INPUT            VALUE 'Y'.
       01  WS-CURR-ACCT                PIC X(10) VALUE SPACES.
       01  WS-TOTALS.
           05  WS-TXN-CNT              PIC 9(5)       COMP-3.
           05  WS-TOT-DR               PIC S9(11)V99  COMP-3.
           05  WS-TOT-CR               PIC S9(11)V99  COMP-3.
       01  STMT-SUMMARY.
           05  SS-ACCT-ID              PIC X(10).
           05  FILLER                  PIC X VALUE SPACE.
           05  SS-TXN-CNT              PIC 9(5).
           05  FILLER                  PIC X VALUE SPACE.
           05  SS-TOT-DR               PIC 9(11).99.
           05  FILLER                  PIC X VALUE SPACE.
           05  SS-TOT-CR               PIC 9(11).99.

       PROCEDURE DIVISION.
       0000-MAIN.
           OPEN INPUT STMTIN
           OPEN OUTPUT STMTOUT
           IF WS-IN-STATUS NOT = '00' OR WS-OUT-STATUS NOT = '00'
               DISPLAY 'STMTGEN: OPEN FAILED ' WS-IN-STATUS ' '
                       WS-OUT-STATUS UPON SYSERR
               MOVE 16 TO RETURN-CODE
               STOP RUN
           END-IF
           PERFORM 8000-READ
           PERFORM UNTIL END-OF-INPUT
               IF PT-ACCT-ID NOT = WS-CURR-ACCT
                   IF WS-CURR-ACCT NOT = SPACES
                       PERFORM 3000-WRITE-SUMMARY
                   END-IF
                   MOVE PT-ACCT-ID TO WS-CURR-ACCT
                   INITIALIZE WS-TOTALS
               END-IF
               ADD 1 TO WS-TXN-CNT
               IF PT-DR-CR = 'D'
                   ADD PT-AMT TO WS-TOT-DR
               ELSE
                   ADD PT-AMT TO WS-TOT-CR
               END-IF
               PERFORM 8000-READ
           END-PERFORM
           IF WS-CURR-ACCT NOT = SPACES
               PERFORM 3000-WRITE-SUMMARY
           END-IF
           CLOSE STMTIN STMTOUT
           STOP RUN.

       3000-WRITE-SUMMARY.
           MOVE WS-CURR-ACCT TO SS-ACCT-ID
           MOVE WS-TXN-CNT TO SS-TXN-CNT
           MOVE WS-TOT-DR TO SS-TOT-DR
           MOVE WS-TOT-CR TO SS-TOT-CR
           WRITE STMTOUT-REC FROM STMT-SUMMARY.

       8000-READ.
           READ STMTIN
               AT END SET END-OF-INPUT TO TRUE
           END-READ.
