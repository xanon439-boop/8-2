.method public final setScenarioID(I)V
    .registers 4

    iput p1, p0, Lage/of/civilizations2/jakowski/lukasz/Game;->scenarioID:I

    const/4 v0, -0x1

    if-ne p1, v0, :select_scenario

    iget-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game;->gameScenarios:Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;

    const-string v1, ""

    iput-object v1, v0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->sActiveScenarioTag:Ljava/lang/String;

    return-void

    :select_scenario
    :try_start_0
    iget-object p1, p0, Lage/of/civilizations2/jakowski/lukasz/Game;->gameScenarios:Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;

    invoke-virtual {p0}, Lage/of/civilizations2/jakowski/lukasz/Game;->getScenarioID()I

    move-result v0

    invoke-virtual {p1, v0}, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->getScenarioTag(I)Ljava/lang/String;

    move-result-object v0

    iput-object v0, p1, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->sActiveScenarioTag:Ljava/lang/String;
    :try_end_0
    .catch Ljava/lang/IndexOutOfBoundsException; {:try_start_0 .. :try_end_0} :catch_0

    goto :goto_0

    :catch_0
    move-exception p1

    iget-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game;->gameScenarios:Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;

    const-string v1, ""

    iput-object v1, v0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->sActiveScenarioTag:Ljava/lang/String;

    sget-boolean v0, Lage/of/civilizations2/jakowski/lukasz/CFG;->LOGS:Z

    if-eqz v0, :cond_0

    invoke-static {p1}, Lage/of/civilizations2/jakowski/lukasz/CFG;->exceptionStack(Ljava/lang/Throwable;)V

    :cond_0
    :goto_0
    return-void
.end method
