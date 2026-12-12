        CFG.game.started=true;
        Tension359.scripted(1,21);
        tick();
        FocusTrees.Node reduce=new FocusTrees.Node();
        reduce.id=args[0]; reduce.tension=Double.parseDouble(args[1]);
        check(reduce.tension==-2,"fixture changed");
        Tension390.focusNode(1,reduce);
        Tension390.focusNode(1,reduce);
        System.out.println(reduce.id+" "+WorldTension.get()+" "+TensionBalance.breakdown());
        check(WorldTension.get()==19 && s.activity==0 && s.event==-2 && s.negativeActivity==0,"source");
        var entries=Tension359.entries(s).get(1);
        check(entries.get(entries.size()-1)==-2f,"country attribution");
        tick();
        FocusTrees.Node increase=new FocusTrees.Node();
        increase.id="positive-control";increase.tension=5;
        Tension390.focusNode(1,increase);
        check(WorldTension.get()==22 && s.activity==0 && s.event==3,"positive release");
        tick();
        check(WorldTension.get()==24 && s.event==2,"queued remainder");
        tick();
        reduce.id="clamp"; reduce.tension=-40;
        Tension390.focusNode(1,reduce);
        check(WorldTension.get()==0 && s.event==-24 && s.activity==0,"clamp");
        check(entries.get(entries.size()-1)==-24f,"actual debit");
        Tension390.focusNode(1,reduce);
        check(s.event==-24,"deduplication");
        System.out.println("D04 PASS 21→19, +5 over two ticks, -40 clamped to -24, duplicate and credit");
    }
}
