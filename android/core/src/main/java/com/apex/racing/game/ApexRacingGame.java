package com.apex.racing.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.apex.racing.career.CareerProgress;
import com.apex.racing.network.ApiClient;
import com.apex.racing.platform.AccountUi;

public final class ApexRacingGame extends Game {
    public CareerProgress career;
    public ApiClient api;
    private String apiBaseUrl = "";
    public final AccountUi accountUi;
    public ApexRacingGame() { this(null); }
    public ApexRacingGame(AccountUi accountUi) { this.accountUi=accountUi; }
    @Override public void create() {
        career = new CareerProgress();
        try {
            String raw=Gdx.files.internal("api.properties").readString("UTF-8");
            for (String line : raw.split("\\r?\\n")) if (line.trim().startsWith("api_base_url=")) apiBaseUrl=line.substring(line.indexOf('=')+1).trim();
        } catch (Exception ignored) { }
        api = new ApiClient(apiBaseUrl);
        setScreen(new MainGameScreen(this));
    }
    @Override public void dispose() {
        if (api != null) api.close();
        super.dispose();
    }
}
