.method protected final loadGame_Scenarios(Z)V
    .registers 5

    invoke-static {}, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s;->read()Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;

    move-result-object v2

    invoke-static {p0, p1}, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s;->selected(Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;Z)Ljava/lang/String;

    move-result-object v1

    sget-object v0, Lage/of/civilizations2/jakowski/lukasz/CFG;->eventsManager:Lage/of/civilizations2/jakowski/lukasz/EventsManager;

    invoke-virtual {v0}, Lage/of/civilizations2/jakowski/lukasz/EventsManager;->init()V

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->tags:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_TagsList:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->internal:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->isInternal:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->civs:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_CivNum:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->names:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Names:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->authors:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Authors:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->wikis:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Wikis:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->ages:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Age:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->years:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Year:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->months:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Month:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->days:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Day:Ljava/util/List;

    iget-object v0, v2, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;->events:Ljava/util/List;

    iput-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_Events:Ljava/util/List;

    iget-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->lScenarios_TagsList:Ljava/util/List;

    invoke-interface {v0}, Ljava/util/List;->size()I

    move-result v0

    sput v0, Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;->SCENARIOS_SIZE:I

    invoke-static {p0, p1, v1, v2}, Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s;->select(Lage/of/civilizations2/jakowski/lukasz/Game_Scenarios;ZLjava/lang/String;Lage/of/civilizations2/jakowski/lukasz/ScenarioIndex399s$Rows;)V

    return-void
.end method
